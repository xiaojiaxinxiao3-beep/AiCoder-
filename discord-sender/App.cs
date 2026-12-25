// 毛玻璃介面（WPF）
using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Threading;
using System.Web.Script.Serialization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Markup;
using System.Windows.Media;
using Microsoft.Win32;

[assembly: AssemblyTitle("Discord 定時發訊")]
[assembly: AssemblyProduct("DiscordSender")]
[assembly: AssemblyVersion("1.0.0.0")]
[assembly: System.Runtime.Versioning.TargetFramework(".NETFramework,Version=v4.8")]

namespace DiscordSender
{
    /// 請 Windows 把視窗後面的畫面模糊掉。
    static class Glass
    {
        [StructLayout(LayoutKind.Sequential)]
        struct Accent { public int State, Flags, Color, Animation; }

        [StructLayout(LayoutKind.Sequential)]
        struct Data { public int Attribute; public IntPtr Pointer; public int Size; }

        [DllImport("user32.dll")]
        static extern int SetWindowCompositionAttribute(IntPtr window, ref Data data);

        [DllImport("user32.dll")]
        static extern int SetWindowRgn(IntPtr window, IntPtr region, bool redraw);

        [DllImport("gdi32.dll")]
        static extern IntPtr CreateRoundRectRgn(int l, int t, int r, int b, int w, int h);

        public static void Apply(Window window, double radius)
        {
            try
            {
                var handle = new WindowInteropHelper(window).Handle;
                int build;
                int.TryParse(Registry.GetValue(@"HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows NT\CurrentVersion",
                    "CurrentBuildNumber", "0") as string, out build);
                // Windows 11 用 Acrylic（4）；Windows 10 用一般模糊（3），拖曳才不會卡
                var accent = new Accent { State = build >= 22000 ? 4 : 3, Color = unchecked((int)0x33281410) };
                var size = Marshal.SizeOf(accent);
                var pointer = Marshal.AllocHGlobal(size);
                Marshal.StructureToPtr(accent, pointer, false);
                var data = new Data { Attribute = 19, Pointer = pointer, Size = size };
                SetWindowCompositionAttribute(handle, ref data);
                Marshal.FreeHGlobal(pointer);

                // 模糊是整個矩形，把視窗裁成圓角
                var matrix = PresentationSource.FromVisual(window).CompositionTarget.TransformToDevice;
                SetWindowRgn(handle, CreateRoundRectRgn(0, 0,
                    (int)Math.Ceiling(window.ActualWidth * matrix.M11) + 1,
                    (int)Math.Ceiling(window.ActualHeight * matrix.M22) + 1,
                    (int)(radius * 2 * matrix.M11), (int)(radius * 2 * matrix.M22)), true);
            }
            catch (EntryPointNotFoundException) { } // 舊系統沒有模糊，就只有半透明
        }
    }

    public class App
    {
        const int MinInterval = 1000;              // 毫秒
        const int MaxInterval = 7 * 24 * 3600 * 1000; // 7 天

        readonly Window window;
        readonly PasswordBox token;
        readonly Button login, start, all, none;
        readonly TextBlock status, channelHint;
        readonly ListBox servers;
        readonly StackPanel channels;
        readonly TextBox message, interval, rounds, log;
        readonly CheckBox mentions;

        readonly string settingsFile = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "DiscordSender", "settings.json");
        readonly Dictionary<string, HashSet<string>> picked = new Dictionary<string, HashSet<string>>();
        readonly Dictionary<string, List<Channel>> cache = new Dictionary<string, List<Channel>>();
        string savedGuild = "";
        Api api;
        CancellationTokenSource job;

        T Find<T>(string name) where T : class { return window.FindName(name) as T; }

        App()
        {
            using (var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("Window.xaml"))
                window = (Window)XamlReader.Load(stream);

            token = Find<PasswordBox>("Token");
            login = Find<Button>("Login");
            start = Find<Button>("Start");
            all = Find<Button>("All");
            none = Find<Button>("None");
            status = Find<TextBlock>("Status");
            channelHint = Find<TextBlock>("ChannelHint");
            servers = Find<ListBox>("Servers");
            channels = Find<StackPanel>("Channels");
            message = Find<TextBox>("Message");
            interval = Find<TextBox>("Interval");
            rounds = Find<TextBox>("Rounds");
            log = Find<TextBox>("Log");
            mentions = Find<CheckBox>("Mentions");

            Find<UIElement>("TitleBar").MouseLeftButtonDown += (s, e) => window.DragMove();
            Find<Button>("Minimize").Click += (s, e) => window.WindowState = WindowState.Minimized;
            Find<Button>("Close").Click += (s, e) => window.Close();
            window.SourceInitialized += (s, e) => window.Dispatcher.BeginInvoke(
                new Action(() => Glass.Apply(window, 18)), System.Windows.Threading.DispatcherPriority.Loaded);
            window.Closing += (s, e) => { Save(); Stop(); };

            login.Click += (s, e) => Login();
            token.KeyDown += (s, e) => { if (e.Key == Key.Enter && login.IsEnabled) Login(); };
            servers.SelectionChanged += (s, e) => ShowChannels();
            all.Click += (s, e) => CheckAll(true);
            none.Click += (s, e) => CheckAll(false);
            start.Click += (s, e) => { if (job == null) Start(); else { Stop(); Write("已停止"); } };

            Load();
        }

        void Write(string text)
        {
            log.AppendText("[" + DateTime.Now.ToString("HH:mm:ss.fff") + "] " + text + "\n");
            if (log.LineCount > 500) log.Text = log.Text.Substring(log.Text.Length / 2);
            log.ScrollToEnd();
        }

        // ---------- 登入、伺服器、頻道 ----------
        async void Login()
        {
            var value = token.Password.Trim().Trim('"');
            if (value == "") { Write("請先貼上 Token"); return; }
            Stop();
            login.IsEnabled = false;
            status.Text = "登入中…";
            try
            {
                var next = new Api(value);
                var name = await next.Me();
                var guilds = await next.Guilds();
                api = next;
                cache.Clear();
                servers.Items.Clear();
                channels.Children.Clear();
                foreach (var guild in guilds)
                    servers.Items.Add(new ListBoxItem { Content = guild.Name, Tag = guild.Id });
                status.Text = "已登入：" + name;
                Write("已登入，共 " + guilds.Count + " 個伺服器");
                var last = servers.Items.Cast<ListBoxItem>().FirstOrDefault(i => (string)i.Tag == savedGuild);
                if (last != null) { servers.SelectedItem = last; servers.ScrollIntoView(last); }
                else if (guilds.Count > 0) servers.SelectedIndex = 0;
            }
            catch (Exception error)
            {
                status.Text = "登入失敗";
                Write("登入失敗：" + Describe(error));
            }
            login.IsEnabled = true;
        }

        static string Describe(Exception error)
        {
            while (error.InnerException != null) error = error.InnerException;
            return error.Message;
        }

        string Selected
        {
            get { var item = servers.SelectedItem as ListBoxItem; return item == null ? null : (string)item.Tag; }
        }

        IEnumerable<CheckBox> Boxes { get { return channels.Children.OfType<CheckBox>(); } }

        async void ShowChannels()
        {
            var guild = Selected;
            channels.Children.Clear();
            start.IsEnabled = job != null;
            if (guild == null) return;
            savedGuild = guild;
            List<Channel> list;
            if (!cache.TryGetValue(guild, out list))
            {
                channelHint.Text = "讀取中…";
                try { list = await api.Channels(guild); }
                catch (Exception error)
                {
                    if (guild == Selected) channelHint.Text = "讀取失敗";
                    Write("讀取頻道失敗：" + Describe(error));
                    return;
                }
                cache[guild] = list;
                if (guild != Selected) return; // 使用者已經點了別的伺服器
            }
            channels.Children.Clear();
            HashSet<string> saved;
            if (!picked.TryGetValue(guild, out saved)) picked[guild] = saved = new HashSet<string>();
            string category = "";
            foreach (var channel in list)
            {
                if (channel.Category != category)
                {
                    category = channel.Category;
                    channels.Children.Add(new TextBlock
                    {
                        Text = category, FontSize = 11, Opacity = 0.55, Margin = new Thickness(4, 8, 0, 2)
                    });
                }
                var id = channel.Id;
                var box = new CheckBox
                {
                    // 包成 TextBlock，名稱裡的底線才不會被當成快捷鍵
                    Content = new TextBlock { Text = "# " + channel.Name, TextTrimming = TextTrimming.CharacterEllipsis },
                    Tag = channel,
                    IsChecked = saved.Contains(id)
                };
                box.Checked += (s, e) => { saved.Add(id); Count(); };
                box.Unchecked += (s, e) => { saved.Remove(id); Count(); };
                channels.Children.Add(box);
            }
            start.IsEnabled = true;
            Count();
        }

        void Count()
        {
            channelHint.Text = "已勾選 " + Boxes.Count(b => b.IsChecked == true) + " / " + Boxes.Count();
        }

        void CheckAll(bool value)
        {
            foreach (var box in Boxes) box.IsChecked = value;
        }

        // ---------- 發送 ----------
        async void Start()
        {
            var targets = Boxes.Where(b => b.IsChecked == true).Select(b => (Channel)b.Tag).ToList();
            var content = message.Text.Replace("\r\n", "\n").Trim();
            int every, times;
            if (targets.Count == 0) { Write("請至少勾選一個頻道"); return; }
            if (content == "" || content.Length > 2000) { Write("訊息不能是空的，也不能超過 2000 字"); return; }
            if (!int.TryParse(interval.Text, out every) || every < MinInterval || every > MaxInterval)
            {
                Write("間隔要填 " + MinInterval + "～" + MaxInterval + " 毫秒的整數");
                return;
            }
            if (!int.TryParse(rounds.Text, out times) || times < 0) { Write("次數要是 0 以上的整數"); return; }

            Save();
            var mine = job = new CancellationTokenSource();
            Running(true);
            Write("開始：" + targets.Count + " 個頻道，每 " + every + " ms 一次");
            try
            {
                await api.SendLoop(targets, content, TimeSpan.FromMilliseconds(every), times,
                    mentions.IsChecked == true, Write, mine.Token);
                Write("已達指定次數，結束");
            }
            catch (OperationCanceledException) { }
            catch (Exception error) { Write(Describe(error)); }
            if (job == mine) { job = null; Running(false); }
        }

        void Stop()
        {
            if (job == null) return;
            job.Cancel();
            job = null;
            Running(false);
        }

        /// 發送中不能改設定：改了也不會套用到正在跑的這一輪。
        void Running(bool on)
        {
            start.Content = on ? "停止發送" : "開始發送";
            start.IsEnabled = on || Boxes.Any();
            foreach (var control in new UIElement[] { servers, channels, all, none, message, interval, rounds, mentions })
                control.IsEnabled = !on;
        }

        // ---------- 設定檔（不存 Token） ----------
        void Load()
        {
            try
            {
                var data = (IDictionary<string, object>)new JavaScriptSerializer()
                    .DeserializeObject(File.ReadAllText(settingsFile));
                message.Text = (string)data["message"];
                interval.Text = (string)data["interval"];
                rounds.Text = (string)data["rounds"];
                mentions.IsChecked = (bool)data["mentions"];
                savedGuild = (string)data["guild"];
                foreach (var pair in (IDictionary<string, object>)data["channels"])
                    picked[pair.Key] = new HashSet<string>(((IEnumerable)pair.Value).Cast<string>());
            }
            catch (IOException) { }
            catch (Exception error) { Write("設定檔讀取失敗：" + error.Message); }
        }

        void Save()
        {
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(settingsFile));
                File.WriteAllText(settingsFile, new JavaScriptSerializer().Serialize(new Dictionary<string, object>
                {
                    { "message", message.Text },
                    { "interval", interval.Text },
                    { "rounds", rounds.Text },
                    { "mentions", mentions.IsChecked == true },
                    { "guild", savedGuild },
                    { "channels", picked.ToDictionary(p => p.Key, p => p.Value.ToArray()) }
                }));
            }
            catch (Exception error) { Write("設定存檔失敗：" + error.Message); }
        }

        [DllImport("winmm.dll")]
        static extern int timeBeginPeriod(int milliseconds);

        [STAThread]
        static void Main()
        {
            timeBeginPeriod(1); // 程式結束時系統會自己還原
            ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
            try
            {
                new Application().Run(new App().window);
            }
            catch (Exception error)
            {
                MessageBox.Show(error.ToString(), "Discord 定時發訊");
            }
        }
    }
}
