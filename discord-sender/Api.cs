// Discord API 與定時發送的邏輯（不含介面）
using System;
using System.Collections;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.Linq;
using System.Net.Http;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace DiscordSender
{
    public class Guild
    {
        public string Id;
        public string Name;
    }

    public class Channel
    {
        public string Id;
        public string Name;
        public string Category;
    }

    public class Reply
    {
        public int Status;
        public object Body;

        public string Text(string key)
        {
            var map = Body as IDictionary<string, object>;
            object value;
            return map != null && map.TryGetValue(key, out value) && value != null
                ? Convert.ToString(value, CultureInfo.InvariantCulture) : "";
        }

        public double RetryAfter
        {
            get
            {
                double seconds;
                return double.TryParse(Text("retry_after"), NumberStyles.Float, CultureInfo.InvariantCulture, out seconds)
                    ? seconds : 5;
            }
        }

        public bool NeedsVerification
        {
            get
            {
                var map = Body as IDictionary<string, object>;
                return Text("code") == "40002" || (map != null && map.ContainsKey("captcha_key"));
            }
        }

        public string Problem
        {
            get { return "HTTP " + Status + " " + Text("message"); }
        }
    }

    public class ApiException : Exception
    {
        public ApiException(string message) : base(message) { }
    }

    public class Api
    {
        const int MaxWait = 30; // 限速超過這麼多秒就不在原地等

        readonly HttpClient http = new HttpClient { Timeout = TimeSpan.FromSeconds(30) };
        readonly JavaScriptSerializer json = new JavaScriptSerializer { MaxJsonLength = 32 * 1024 * 1024 };
        readonly string token;
        readonly string root = "https://discord.com/api/v10";

        public Api(string token)
        {
            this.token = token;
#if TEST
            root = Environment.GetEnvironmentVariable("SENDER_TEST_API") ?? root;
#endif
        }

        public async Task<Reply> Call(HttpMethod method, string path, object body, CancellationToken cancel)
        {
            for (int attempt = 0; ; attempt++)
            {
                var request = new HttpRequestMessage(method, root + path);
                request.Headers.TryAddWithoutValidation("Authorization", token);
                request.Headers.TryAddWithoutValidation("User-Agent", "DiscordSender/1.0");
                if (body != null)
                    request.Content = new StringContent(json.Serialize(body), Encoding.UTF8, "application/json");

                var reply = new Reply();
                using (request)
                using (var response = await http.SendAsync(request, cancel))
                {
                    reply.Status = (int)response.StatusCode;
                    var text = await response.Content.ReadAsStringAsync();
                    try { reply.Body = json.DeserializeObject(text); }
                    catch (ArgumentException) { } // 不是 JSON（例如閘道錯誤頁）
                }

                if (reply.Status != 429 || attempt > 0 || reply.RetryAfter > MaxWait)
                    return reply;
                await Task.Delay(TimeSpan.FromSeconds(reply.RetryAfter + 0.5), cancel);
            }
        }

        async Task<Reply> Get(string path)
        {
            var reply = await Call(HttpMethod.Get, path, null, CancellationToken.None);
            if (reply.Status == 401) throw new ApiException("Token 不正確或已失效");
            if (reply.NeedsVerification) throw new ApiException("Discord 要求帳號驗證，請先到 Discord 完成");
            if (reply.Status != 200) throw new ApiException(reply.Problem);
            return reply;
        }

        static IEnumerable<IDictionary<string, object>> Items(Reply reply)
        {
            var list = reply.Body as IEnumerable;
            return list == null ? Enumerable.Empty<IDictionary<string, object>>()
                : list.OfType<IDictionary<string, object>>();
        }

        static string Field(IDictionary<string, object> map, string key)
        {
            object value;
            return map.TryGetValue(key, out value) && value != null
                ? Convert.ToString(value, CultureInfo.InvariantCulture) : "";
        }

        static int Number(IDictionary<string, object> map, string key)
        {
            int n;
            return int.TryParse(Field(map, key), out n) ? n : 0;
        }

        public async Task<string> Me()
        {
            var reply = await Get("/users/@me");
            var name = reply.Text("global_name");
            return name != "" ? name : reply.Text("username");
        }

        public async Task<List<Guild>> Guilds()
        {
            return Items(await Get("/users/@me/guilds?limit=200"))
                .Select(g => new Guild { Id = Field(g, "id"), Name = Field(g, "name") })
                .OrderBy(g => g.Name, StringComparer.CurrentCultureIgnoreCase)
                .ToList();
        }

        /// 文字頻道（0）與公告頻道（5），照 Discord 左側的順序。
        public async Task<List<Channel>> Channels(string guildId)
        {
            var all = Items(await Get("/guilds/" + guildId + "/channels")).ToList();
            var categories = all.Where(c => Number(c, "type") == 4).ToDictionary(c => Field(c, "id"));
            return all
                .Where(c => Number(c, "type") == 0 || Number(c, "type") == 5)
                .Select(c =>
                {
                    IDictionary<string, object> parent;
                    categories.TryGetValue(Field(c, "parent_id"), out parent);
                    return new
                    {
                        Order = parent == null ? -1 : Number(parent, "position"),
                        Position = Number(c, "position"),
                        Channel = new Channel
                        {
                            Id = Field(c, "id"),
                            Name = Field(c, "name"),
                            Category = parent == null ? "" : Field(parent, "name")
                        }
                    };
                })
                .OrderBy(x => x.Order).ThenBy(x => x.Channel.Category).ThenBy(x => x.Position)
                .Select(x => x.Channel)
                .ToList();
        }

        /// 每隔 interval 把訊息發到所有頻道；rounds 為 0 代表一直發。
        public async Task SendLoop(IEnumerable<Channel> channels, string content, TimeSpan interval,
                                   int rounds, bool mentions, Action<string> log, CancellationToken cancel)
        {
            var targets = channels.ToList();
            var body = new Dictionary<string, object> { { "content", content } };
            if (!mentions)
                body["allowed_mentions"] = new Dictionary<string, object> { { "parse", new string[0] } };

            var clock = Stopwatch.StartNew();
            var due = TimeSpan.Zero; // 這一輪預定開始的時間
            for (int round = 1; ; round++)
            {
                foreach (var channel in targets.ToList())
                {
                    var head = "第 " + round + " 次 → #" + channel.Name + " ";
                    try
                    {
                        var reply = await Call(HttpMethod.Post, "/channels/" + channel.Id + "/messages", body, cancel);
                        if (reply.Status == 401) throw new ApiException("Token 已失效");
                        if (reply.NeedsVerification)
                            throw new ApiException("Discord 要求帳號驗證，已停止。請先到 Discord 完成");
                        if (reply.Status == 200) log(head + "已發送");
                        else if (reply.Status == 403 || reply.Status == 404)
                        {
                            targets.Remove(channel);
                            log(head + "沒有權限或頻道不存在，之後略過");
                        }
                        else if (reply.Status == 429)
                            log(head + "限速中（慢速模式？還要 " + Math.Ceiling(reply.RetryAfter) + " 秒），這次略過");
                        else log(head + "失敗：" + reply.Problem);
                    }
                    catch (HttpRequestException error)
                    {
                        log(head + "網路錯誤：" + (error.InnerException ?? error).Message);
                    }
                    catch (TaskCanceledException)
                    {
                        cancel.ThrowIfCancellationRequested();
                        log(head + "逾時");
                    }
                    if (channel != targets.LastOrDefault()) await Task.Delay(200, cancel); // 頻道之間停一下
                }
                if (targets.Count == 0) throw new ApiException("沒有可以發送的頻道了");
                if (rounds > 0 && round >= rounds) return;
                due += interval;
                var wait = due - clock.Elapsed;
                if (wait > TimeSpan.Zero) await Task.Delay(wait, cancel);
                else due = clock.Elapsed; // 落後了就從現在重新排，不連續補發
            }
        }
    }
}
