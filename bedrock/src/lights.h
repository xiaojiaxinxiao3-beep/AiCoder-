// Light effects for the Bedrock client. Included by assist.cpp after its drawing helpers.
//
// Like everything else here, these read nothing from the game. They only know what the keyboard and
// mouse did: jump was pressed, left was clicked, the mouse turned, the cursor moved. So they are
// drawn on the screen (a second, click-through layered window), not in the world:
//   Jump Ring     a flat ring low on the screen when jump is pressed
//   Meteor Orbit  lights circling the view, swung behind when the mouse turns fast
//   Hit Wave      a ring at the crosshair on a left click (it cannot tell whether the click hit)
//   Drag Trail    a tail behind the cursor while a menu or the inventory is open

namespace lights {

HWND window;
volatile LONG leftClicks = 0, moveX = 0, moveY = 0;   // written by the mouse hook and click()

static const wchar_t* IDS[] = {L"jump_ring", L"meteor_orbit", L"hit_wave", L"drag_trail"};
enum { JUMP, ORBIT, HIT, TRAIL, COUNT };

struct Values { bool on; double v[8]; };

static Color hue(double degrees, double alpha, double white = 0) {
    double h = fmod(fmod(degrees, 360) + 360, 360) / 60, s = .78 * (1 - white), c = s, x = c * (1 - fabs(fmod(h, 2) - 1)), m = 1 - c;
    double r = 0, g = 0, b = 0;
    switch ((int) h) { case 0: r = c; g = x; break; case 1: r = x; g = c; break; case 2: g = c; b = x; break;
                       case 3: g = x; b = c; break; case 4: r = x; b = c; break; default: r = c; b = x; }
    auto byte = [](double f) { return (BYTE) std::max(0.0, std::min(255.0, f * 255)); };
    return Color(byte(alpha), byte(r + m), byte(g + m), byte(b + m));
}

static Color blend(Color a, Color b, double f, double alphaScale = 1) {
    f = std::max(0.0, std::min(1.0, f));
    auto mix = [&](int x, int y) { return (BYTE) std::max(0.0, std::min(255.0, x + (y - x) * f)); };
    return Color((BYTE) std::max(0.0, std::min(255.0, (a.GetA() + (b.GetA() - a.GetA()) * f) * alphaScale)), mix(a.GetR(), b.GetR()), mix(a.GetG(), b.GetG()), mix(a.GetB(), b.GetB()));
}

/** A soft disc: full colour in the middle, nothing at the edge. */
static void dot(Graphics& g, float x, float y, float radius, Color c) {
    if (radius < .5f || c.GetA() == 0) return;
    GraphicsPath path; path.AddEllipse(x - radius, y - radius, radius * 2, radius * 2);
    PathGradientBrush brush(&path);
    Color edge(0, c.GetR(), c.GetG(), c.GetB()); int n = 1;
    brush.SetCenterColor(c); brush.SetSurroundColors(&edge, &n);
    g.FillPath(&brush, &path);
}

/** A ring drawn as short arcs so colour, width and brightness can change along it. `weight(angle)` is 0..1. */
static void ring(Graphics& g, float cx, float cy, float rx, float ry, float tilt, Color a, Color b, float width, double alpha,
                 const std::function<double(double)>& weight) {
    if (rx < 1 || ry < 1 || alpha <= 0) return;
    GraphicsState state = g.Save();
    g.TranslateTransform(cx, cy); g.RotateTransform(tilt);
    const int parts = 60;
    for (int pass = 0; pass < 3; pass++) {
        // wide and faint first, then the body, then a thin bright rim: the "frosted" look
        float w = pass == 0 ? width * 3.2f : pass == 1 ? width : std::max(1.f, width * .28f);
        double strength = pass == 0 ? .26 : pass == 1 ? .72 : 1;
        for (int i = 0; i < parts; i++) {
            double angle = (i + .5) / parts * 360, k = weight(angle);
            if (k <= .01) continue;
            Color c = blend(a, b, .5 - .5 * cos(angle * 3.14159265 / 180));
            if (pass == 2) c = blend(c, Color(255, 255, 255, 255), .7);
            Pen pen(Color((BYTE) std::min(255.0, 255 * alpha * strength * k), c.GetR(), c.GetG(), c.GetB()), w * (float) (.45 + .55 * k));
            g.DrawArc(&pen, -rx, -ry, rx * 2, ry * 2, (float) (i * 360.0 / parts) - .4f, 360.f / parts + .8f);
        }
    }
    g.Restore(state);
}

struct Wave { ULONGLONG born; float tilt; };
struct Sample { ULONGLONG at; float x, y; };

static std::vector<Wave> jumps, hits;
static std::vector<Sample> trail;
static double lagYaw = 0, lagPitch = 0, turn = 0;

static bool draw(Graphics& g, float w, float h, const Values* m, ULONGLONG now, bool inWorld, bool cursorShown, POINT cursor) {
    bool any = false;
    float unit = h / 720;

    if (m[ORBIT].on && inWorld) {
        int count = (int) m[ORBIT].v[0];
        Color head = hue(m[ORBIT].v[1], 1), tail = hue(m[ORBIT].v[2], 1);
        double strength = m[ORBIT].v[3] / 100, size = m[ORBIT].v[5] * unit;
        for (int i = 0; i < count; i++) {
            double base = turn + 6.2831853 * i / count;
            for (int j = 13; j >= 0; j--) {
                // older samples follow the swing less: the tail bends when the view turns
                double a = base - j * .045 + lagYaw * (1 + j * .06);
                double px = cos(a) * 1.6, pz = sin(a) * 1.6, py = -.42 + .22 * sin(a * 1 + turn * .31) + lagPitch * (1 + j * .06);
                if (pz < .3) continue;
                float sx = w / 2 + (float) (px / pz) * h * .8f, sy = h / 2 - (float) (py / pz) * h * .8f;
                double fade = 1 - j / 14.0, close = std::min(1.0, (pz - .3) / .35);
                float radius = (float) (size * (.35 + .65 * fade) * 1.6 / pz);
                Color c = blend(head, tail, j / 9.0);
                dot(g, sx, sy, radius * 2.6f, Color((BYTE) (255 * std::min(1.0, strength * .55 * fade * close)), c.GetR(), c.GetG(), c.GetB()));
                if (j < 7) dot(g, sx, sy, radius, blend(c, Color(255, 255, 255, 255), .8 - j * .11, std::min(1.0, strength * fade * close)));
            }
        }
        any = true;
    }

    if (m[JUMP].on || !jumps.empty()) {
        Color a = hue(m[JUMP].v[0], 1), b = hue(m[JUMP].v[1], 1);
        double life = m[JUMP].v[4], strength = m[JUMP].v[2] / 100;
        for (auto& wave : jumps) {
            double t = (now - wave.born) / life; if (t >= 1) continue;
            double grow = 1 - pow(1 - t, 3), fade = pow(1 - t, 1.4) * strength;
            float rx = (float) (m[JUMP].v[3] / 100 * h * grow), ry = rx * .26f, cy = h * .93f;
            // milky fill between two radii, then the rims
            { GraphicsPath band; band.AddEllipse(w / 2 - rx, cy - ry, rx * 2, ry * 2); band.AddEllipse(w / 2 - rx * .72f, cy - ry * .72f, rx * 1.44f, ry * 1.44f);
              LinearGradientBrush brush(PointF(w / 2 - rx - 1, 0), PointF(w / 2 + rx + 1, 0), blend(a, Color(255, 255, 255, 255), .35, fade * .46), blend(b, Color(255, 255, 255, 255), .35, fade * .46));
              g.FillPath(&brush, &band); }
            ring(g, w / 2, cy, rx, ry, 0, a, b, 5 * unit, fade, [](double) { return 1.0; });
            ring(g, w / 2, cy, rx * .72f, ry * .72f, 0, b, a, 2.5f * unit, fade * .6, [](double) { return 1.0; });
            any = true;
        }
    }

    if (m[HIT].on || !hits.empty()) {
        Color a = hue(m[HIT].v[0], 1), b = hue(m[HIT].v[1], 1);
        double life = m[HIT].v[4], strength = m[HIT].v[2] / 100;
        for (auto& wave : hits) {
            double t = (now - wave.born) / life; if (t >= 1) continue;
            double grow = 1 - pow(1 - t, 3), fade = pow(1 - t, 1.3) * strength;
            float r = (float) (m[HIT].v[3] / 100 * h * grow);
            // bright on the leading side and thinning out behind it, like a sword wave
            auto front = [](double angle) { double c = cos((angle - 270) * 3.14159265 / 180); return .12 + .88 * pow(std::max(0.0, .5 + .5 * c), 2.2); };
            ring(g, w / 2, h / 2, r, r * .42f, wave.tilt, a, b, (float) (9 * unit * (1 - t * .5)), fade, front);
            ring(g, w / 2, h / 2, r * 1.12f, r * .47f, wave.tilt, b, a, 3 * unit, fade * .5, front);
            any = true;
        }
    }

    if (m[TRAIL].on && cursorShown && trail.size() > 1) {
        Color a = hue(m[TRAIL].v[0], 1), b = hue(m[TRAIL].v[1], 1);
        double life = m[TRAIL].v[3], strength = m[TRAIL].v[2] / 100; float width = (float) m[TRAIL].v[4] * unit;
        float span = 0;
        for (size_t i = 1; i < trail.size(); i++) span += fabsf(trail[i].x - trail[i - 1].x) + fabsf(trail[i].y - trail[i - 1].y);
        if (span > 6) {
            for (int pass = 0; pass < 3; pass++) {
                for (size_t i = 1; i < trail.size(); i++) {
                    double age = 1 - (now - trail[i].at) / life; if (age <= 0) continue;
                    Color c = blend(b, a, age);
                    if (pass == 2) c = blend(c, Color(255, 255, 255, 255), .7);
                    float wd = (float) (width * age) * (pass == 0 ? 2.6f : pass == 1 ? 1 : .3f);
                    double al = strength * age * (pass == 0 ? .28 : pass == 1 ? .7 : 1);
                    Pen pen(Color((BYTE) std::min(255.0, 255 * al), c.GetR(), c.GetG(), c.GetB()), std::max(1.f, wd));
                    pen.SetStartCap(LineCapRound); pen.SetEndCap(LineCapRound);
                    g.DrawLine(&pen, trail[i - 1].x, trail[i - 1].y, trail[i].x, trail[i].y);
                }
            }
            dot(g, (float) cursor.x, (float) cursor.y, width * 1.8f, blend(a, Color(255, 255, 255, 255), .5, std::min(1.0, strength * .6)));
            any = true;
        }
    }
    return any;
}

static DWORD WINAPI thread(LPVOID) {
    WNDCLASSW wc{}; wc.lpfnWndProc = DefWindowProcW; wc.hInstance = g_self; wc.lpszClassName = L"AiCoderAssistLights";
    RegisterClassW(&wc);
    const DWORD style = WS_EX_LAYERED | WS_EX_TOPMOST | WS_EX_TOOLWINDOW | WS_EX_TRANSPARENT | WS_EX_NOACTIVATE;
    window = CreateWindowExW(style, wc.lpszClassName, L"AiCoder Assist Lights", WS_POPUP, 0, 0, 100, 100, nullptr, nullptr, g_self, nullptr);

    HDC screen = GetDC(nullptr), memory = CreateCompatibleDC(screen);
    HBITMAP dib = nullptr; HGDIOBJ old = nullptr; void* bits = nullptr; int dibW = 0, dibH = 0;
    bool shown = false, spaceWasDown = false;
    LONG seenLeft = leftClicks;
    ULONGLONG last = nowMs();
    Values m[COUNT];

    while (g_running) {
        MSG msg;
        while (PeekMessageW(&msg, nullptr, 0, 0, PM_REMOVE)) DispatchMessageW(&msg);
        ULONGLONG now = nowMs();
        double dt = std::min(.1, (now - last) / 1000.0); last = now;

        EnterCriticalSection(&g_lock);
        for (int i = 0; i < COUNT; i++) {
            m[i].on = false;
            for (auto& module : g_modules) if (!wcscmp(module.id, IDS[i])) {
                m[i].on = module.on;
                for (size_t k = 0; k < module.settings.size() && k < 8; k++) m[i].v[k] = module.settings[k].value;
            }
        }
        LeaveCriticalSection(&g_lock);

        HWND game = g_game;
        RECT r{};
        bool have = game && IsWindow(game) && !IsIconic(game) && !g_menu && GetForegroundWindow() == game;
        if (have) { RECT client; GetClientRect(game, &client); POINT origin{0, 0}; ClientToScreen(game, &origin);
                    r = {origin.x, origin.y, origin.x + client.right, origin.y + client.bottom}; have = client.right > 200 && client.bottom > 150; }
        bool hidden = cursorHidden(), inWorld = have && hidden;

        // what the input did since the last frame
        SHORT space = GetAsyncKeyState(VK_SPACE);
        bool spaceDown = (space & 0x8000) != 0;
        if (inWorld && m[JUMP].on && ((spaceDown && !spaceWasDown) || ((space & 1) && !spaceDown && !spaceWasDown))) jumps.push_back({now, 0});
        spaceWasDown = spaceDown;
        LONG lefts = leftClicks;
        if (lefts != seenLeft && inWorld && m[HIT].on) {
            if (hits.size() < 12) hits.push_back({now, (float) (rand() % 50 - 25)});
        }
        seenLeft = lefts;
        LONG dx = InterlockedExchange(&moveX, 0), dy = InterlockedExchange(&moveY, 0);
        double lag = m[ORBIT].v[6] / 100;
        if (inWorld) { lagYaw += dx * .0022 * lag; lagPitch += dy * .0016 * lag; }
        lagYaw = std::max(-1.6, std::min(1.6, lagYaw)) * exp(-dt * 3.2);
        lagPitch = std::max(-.8, std::min(.8, lagPitch)) * exp(-dt * 3.2);
        turn += dt * m[ORBIT].v[4] / 100 * 2.2;
        if (turn > 6.2831853 * 100) turn -= 6.2831853 * 100;

        jumps.erase(std::remove_if(jumps.begin(), jumps.end(), [&](const Wave& wave) { return now - wave.born >= (ULONGLONG) m[JUMP].v[4]; }), jumps.end());
        hits.erase(std::remove_if(hits.begin(), hits.end(), [&](const Wave& wave) { return now - wave.born >= (ULONGLONG) m[HIT].v[4]; }), hits.end());

        POINT cursor{0, 0}; GetCursorPos(&cursor);
        bool cursorShown = have && !hidden;
        if (cursorShown && m[TRAIL].on && (m[TRAIL].v[5] < .5 || g_physLeft)) {
            float x = (float) (cursor.x - r.left), y = (float) (cursor.y - r.top);
            if (trail.empty() || trail.back().x != x || trail.back().y != y) trail.push_back({now, x, y});
        }
        trail.erase(std::remove_if(trail.begin(), trail.end(), [&](const Sample& s) { return now - s.at >= (ULONGLONG) m[TRAIL].v[3]; }), trail.end());
        if (!cursorShown || !m[TRAIL].on) trail.clear();
        cursor.x -= r.left; cursor.y -= r.top;

        bool wanted = have && ((m[ORBIT].on && inWorld) || !jumps.empty() || !hits.empty() || (cursorShown && trail.size() > 1));
        if (!wanted) {
            if (shown) { ShowWindow(window, SW_HIDE); shown = false; }
            if (!have) { jumps.clear(); hits.clear(); }
            Sleep(have ? 8 : 40);
            continue;
        }

        int w = r.right - r.left, h = r.bottom - r.top;
        if (w != dibW || h != dibH || !dib) {
            if (dib) { SelectObject(memory, old); DeleteObject(dib); }
            BITMAPINFO info{}; info.bmiHeader.biSize = sizeof(BITMAPINFOHEADER); info.bmiHeader.biWidth = w; info.bmiHeader.biHeight = -h;
            info.bmiHeader.biPlanes = 1; info.bmiHeader.biBitCount = 32;
            dib = CreateDIBSection(screen, &info, DIB_RGB_COLORS, &bits, nullptr, 0);
            if (!dib) { dibW = dibH = 0; Sleep(40); continue; }
            old = SelectObject(memory, dib); dibW = w; dibH = h;
        }
        memset(bits, 0, (size_t) w * h * 4);
        {
            Bitmap surface(w, h, w * 4, PixelFormat32bppPARGB, (BYTE*) bits);
            Graphics g(&surface);
            g.SetSmoothingMode(SmoothingModeAntiAlias);
            draw(g, (float) w, (float) h, m, now, inWorld, cursorShown, cursor);
        }
        POINT position{r.left, r.top}, zero{0, 0}; SIZE size{w, h};
        BLENDFUNCTION blendFn{AC_SRC_OVER, 0, 255, AC_SRC_ALPHA};
        UpdateLayeredWindow(window, screen, &position, &size, memory, &zero, 0, &blendFn, ULW_ALPHA);
        if (!shown) { ShowWindow(window, SW_SHOWNOACTIVATE); SetWindowPos(window, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE); shown = true; }
        Sleep(12);
    }
    if (dib) { SelectObject(memory, old); DeleteObject(dib); }
    DeleteDC(memory); ReleaseDC(nullptr, screen);
    DestroyWindow(window); window = nullptr;
    UnregisterClassW(wc.lpszClassName, g_self);
    return 0;
}

}  // namespace lights
