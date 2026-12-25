"""Discord 定時自動發訊（Bot 帳號）。

選一個伺服器、勾選多個頻道、設定間隔，按「開始」就會定時發送。
"""
import asyncio
import json
import os
import queue
import threading
import time
import tkinter as tk
from pathlib import Path
from tkinter import messagebox, ttk

import discord

SETTINGS_FILE = Path(__file__).with_name("settings.json")
UNITS = {"秒": 1, "分鐘": 60, "小時": 3600}
MIN_INTERVAL = 10  # 秒。太頻繁會被 Discord 限速
CHANNEL_GAP = 1    # 同一輪裡，頻道和頻道之間停幾秒


async def send_loop(client, channel_ids, content, interval, rounds, mentions, log):
    """每隔 interval 秒把 content 發到所有頻道；rounds 為 0 代表一直發。"""
    allowed = discord.AllowedMentions.all() if mentions else discord.AllowedMentions.none()
    loop = asyncio.get_running_loop()
    done = 0
    while True:
        started = loop.time()
        done += 1
        for index, channel_id in enumerate(channel_ids):
            if index:
                await asyncio.sleep(CHANNEL_GAP)
            channel = client.get_channel(channel_id)
            if channel is None:
                log(f"找不到頻道 {channel_id}（可能被刪除，或 Bot 被移出）")
                continue
            try:
                await channel.send(content, allowed_mentions=allowed)
                log(f"第 {done} 次 → #{channel.name} 已發送")
            except discord.Forbidden:
                log(f"第 {done} 次 → #{channel.name} 失敗：Bot 沒有發言權限")
            except (discord.HTTPException, OSError) as error:
                log(f"第 {done} 次 → #{channel.name} 失敗：{error}")
        if rounds and done >= rounds:
            return
        await asyncio.sleep(max(0, interval - (loop.time() - started)))


def snapshot(client):
    """列出 Bot 所在的伺服器，以及每個伺服器裡它能發言的文字頻道。"""
    guilds = []
    for guild in sorted(client.guilds, key=lambda g: g.name.lower()):
        channels = []
        for channel in guild.text_channels:
            perms = channel.permissions_for(guild.me)
            if perms.view_channel and perms.send_messages:
                category = f"（{channel.category.name}）" if channel.category else ""
                channels.append((channel.id, f"#{channel.name}{category}"))
        guilds.append((guild.id, guild.name, channels))
    return guilds


class App:
    def __init__(self, root):
        self.root = root
        self.events = queue.Queue()  # 背景執行緒 → 畫面
        self.client = None
        self.loop = None
        self.job = None
        self.guilds = []
        self.shown_guild = None
        self.saved = self.load_settings()
        # 每個伺服器各自記住勾選的頻道
        self.picked = {int(k): set(v) for k, v in self.saved.get("channels", {}).items()}
        self.build()
        root.protocol("WM_DELETE_WINDOW", self.close)
        root.after(100, self.poll)

    # ---------- 畫面 ----------
    def build(self):
        self.root.title("Discord 定時發訊")
        self.root.minsize(520, 640)
        frame = ttk.Frame(self.root, padding=10)
        frame.pack(fill="both", expand=True)
        frame.columnconfigure(1, weight=1)

        ttk.Label(frame, text="Bot Token").grid(row=0, column=0, sticky="w")
        self.token = tk.StringVar(value=os.environ.get("DISCORD_TOKEN", ""))
        ttk.Entry(frame, textvariable=self.token, show="*").grid(row=0, column=1, sticky="ew", padx=5)
        self.connect_button = ttk.Button(frame, text="連線", command=self.connect)
        self.connect_button.grid(row=0, column=2)

        ttk.Label(frame, text="伺服器").grid(row=1, column=0, sticky="w", pady=5)
        self.guild_box = ttk.Combobox(frame, state="readonly")
        self.guild_box.grid(row=1, column=1, columnspan=2, sticky="ew", padx=(5, 0))
        self.guild_box.bind("<<ComboboxSelected>>", lambda _: self.show_channels())

        ttk.Label(frame, text="頻道\n（點一下勾選）").grid(row=2, column=0, sticky="nw")
        box = ttk.Frame(frame)
        box.grid(row=2, column=1, columnspan=2, sticky="nsew", padx=(5, 0))
        self.channel_list = tk.Listbox(box, selectmode="multiple", height=10, exportselection=False)
        scroll = ttk.Scrollbar(box, command=self.channel_list.yview)
        self.channel_list.config(yscrollcommand=scroll.set)
        self.channel_list.pack(side="left", fill="both", expand=True)
        scroll.pack(side="right", fill="y")
        frame.rowconfigure(2, weight=2)

        buttons = ttk.Frame(frame)
        buttons.grid(row=3, column=1, sticky="w", padx=5, pady=2)
        ttk.Button(buttons, text="全選",
                   command=lambda: self.channel_list.select_set(0, "end")).pack(side="left")
        ttk.Button(buttons, text="全不選",
                   command=lambda: self.channel_list.select_clear(0, "end")).pack(side="left", padx=5)

        ttk.Label(frame, text="訊息內容").grid(row=4, column=0, sticky="nw", pady=5)
        self.message = tk.Text(frame, height=5, wrap="word")
        self.message.grid(row=4, column=1, columnspan=2, sticky="nsew", padx=(5, 0), pady=5)
        self.message.insert("1.0", self.saved.get("message", ""))
        frame.rowconfigure(4, weight=1)

        timing = ttk.Frame(frame)
        timing.grid(row=5, column=1, columnspan=2, sticky="w", padx=5)
        ttk.Label(frame, text="發送間隔").grid(row=5, column=0, sticky="w")
        self.interval = tk.StringVar(value=self.saved.get("interval", "5"))
        ttk.Entry(timing, textvariable=self.interval, width=8).pack(side="left")
        self.unit = ttk.Combobox(timing, values=list(UNITS), width=6, state="readonly")
        self.unit.set(self.saved.get("unit", "分鐘"))
        self.unit.pack(side="left", padx=5)
        ttk.Label(timing, text="次數（0 = 不限）").pack(side="left", padx=(15, 5))
        self.rounds = tk.StringVar(value=self.saved.get("rounds", "0"))
        ttk.Entry(timing, textvariable=self.rounds, width=6).pack(side="left")

        self.mentions = tk.BooleanVar(value=False)
        ttk.Checkbutton(frame, text="允許訊息裡的 @everyone / @身分組 真的通知人",
                        variable=self.mentions).grid(row=6, column=1, columnspan=2, sticky="w", padx=5, pady=5)

        self.start_button = ttk.Button(frame, text="開始發送", command=self.toggle, state="disabled")
        self.start_button.grid(row=7, column=0, columnspan=3, sticky="ew", pady=5)

        self.log_box = tk.Text(frame, height=8, state="disabled", wrap="word")
        self.log_box.grid(row=8, column=0, columnspan=3, sticky="nsew")
        frame.rowconfigure(8, weight=1)

    def log(self, text):
        """任何執行緒都可以呼叫。"""
        self.events.put(("log", f"[{time.strftime('%H:%M:%S')}] {text}"))

    def poll(self):
        while not self.events.empty():
            kind, data = self.events.get()
            if kind == "log":
                self.log_box.config(state="normal")
                self.log_box.insert("end", data + "\n")
                self.log_box.see("end")
                self.log_box.config(state="disabled")
            elif kind == "guilds":
                self.set_guilds(data)
            elif kind == "stopped" and data is self.job:
                self.job = None
                self.start_button.config(text="開始發送")
            elif kind == "offline":
                self.stop()
                self.client = None
                self.start_button.config(state="disabled")
                self.connect_button.config(state="normal")
        self.root.after(100, self.poll)

    # ---------- 伺服器與頻道 ----------
    def set_guilds(self, guilds):
        self.remember_channels()
        current = self.shown_guild or self.saved.get("guild")
        self.guilds = guilds
        self.shown_guild = None
        self.guild_box.config(values=[name for _, name, _ in guilds])
        if not guilds:
            self.guild_box.set("")
            self.channel_list.delete(0, "end")
            self.log("這個 Bot 還沒加入任何伺服器，請先邀請它")
            return
        ids = [guild_id for guild_id, _, _ in guilds]
        self.guild_box.current(ids.index(current) if current in ids else 0)
        self.show_channels()
        self.start_button.config(state="normal")

    def remember_channels(self):
        for guild_id, _, channels in self.guilds:
            if guild_id == self.shown_guild:
                self.picked[guild_id] = {channels[i][0] for i in self.channel_list.curselection()}

    def show_channels(self):
        self.remember_channels()
        guild_id, _, channels = self.guilds[self.guild_box.current()]
        self.shown_guild = guild_id
        self.channel_list.delete(0, "end")
        for index, (channel_id, label) in enumerate(channels):
            self.channel_list.insert("end", label)
            if channel_id in self.picked.get(guild_id, ()):
                self.channel_list.select_set(index)

    # ---------- 連線 ----------
    def connect(self):
        token = self.token.get().strip()
        if not token:
            messagebox.showwarning("缺少 Token", "請先貼上 Bot Token")
            return
        self.connect_button.config(state="disabled")
        self.log("連線中…")
        threading.Thread(target=lambda: asyncio.run(self.run_bot(token)), daemon=True).start()

    async def run_bot(self, token):
        self.loop = asyncio.get_running_loop()
        client = discord.Client(intents=discord.Intents(guilds=True))
        self.client = client

        @client.event
        async def on_ready():
            self.log(f"已登入：{client.user}")
            self.events.put(("guilds", snapshot(client)))

        try:
            async with client:
                await client.start(token)
        except discord.LoginFailure:
            self.log("登入失敗：Token 不正確")
        except Exception as error:  # 網路錯誤等，顯示在畫面上
            self.log(f"連線中斷：{error}")
        finally:
            self.events.put(("offline", None))

    # ---------- 發送 ----------
    def toggle(self):
        if self.job:
            self.stop()
            self.log("已停止")
        else:
            self.start()

    def start(self):
        self.remember_channels()
        _, _, channels = self.guilds[self.guild_box.current()]
        channel_ids = [channels[i][0] for i in self.channel_list.curselection()]
        content = self.message.get("1.0", "end").strip()
        try:
            interval = float(self.interval.get()) * UNITS[self.unit.get()]
            rounds = int(self.rounds.get())
            if not (MIN_INTERVAL <= interval < float("inf")) or rounds < 0:
                raise ValueError
        except ValueError:
            messagebox.showwarning("設定錯誤", f"間隔最少 {MIN_INTERVAL} 秒，次數要是 0 以上的整數")
            return
        if not channel_ids:
            messagebox.showwarning("沒有頻道", "請至少勾選一個頻道")
            return
        if not content or len(content) > 2000:
            messagebox.showwarning("訊息錯誤", "訊息不能是空的，也不能超過 2000 字")
            return

        self.save_settings()
        self.job = asyncio.run_coroutine_threadsafe(
            send_loop(self.client, channel_ids, content, interval, rounds,
                      self.mentions.get(), self.log),
            self.loop)
        self.job.add_done_callback(self.finished)
        self.start_button.config(text="停止發送")
        self.log(f"開始：{len(channel_ids)} 個頻道，每 {self.interval.get()} {self.unit.get()}一次")

    def finished(self, job):
        if not job.cancelled():
            error = job.exception()
            self.log(f"發送中斷：{error}" if error else "已達指定次數，結束")
        self.events.put(("stopped", job))

    def stop(self):
        if self.job:
            self.job.cancel()
            self.job = None
            self.start_button.config(text="開始發送")

    # ---------- 設定檔（不存 Token） ----------
    def load_settings(self):
        try:
            return json.loads(SETTINGS_FILE.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            return {}

    def save_settings(self):
        self.remember_channels()
        data = {
            "guild": self.shown_guild or self.saved.get("guild"),
            "channels": {str(k): sorted(v) for k, v in self.picked.items()},
            "message": self.message.get("1.0", "end").strip(),
            "interval": self.interval.get(),
            "unit": self.unit.get(),
            "rounds": self.rounds.get(),
        }
        try:
            SETTINGS_FILE.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
        except OSError as error:
            self.log(f"設定存檔失敗：{error}")

    def close(self):
        self.save_settings()
        self.stop()
        if self.client and self.loop and self.loop.is_running():
            try:
                asyncio.run_coroutine_threadsafe(self.client.close(), self.loop).result(timeout=3)
            except Exception:
                pass  # 要關視窗了，關不乾淨也沒關係
        self.root.destroy()


if __name__ == "__main__":
    window = tk.Tk()
    App(window)
    window.mainloop()
