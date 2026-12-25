# Discord 定時發訊

選伺服器、勾選多個頻道、設定多久發一次。用的是 Discord 官方的 **Bot 帳號**。
不要改用個人帳號的 Token：那違反 Discord 條款，帳號可能被停權。

## 1. 建立 Bot（只要做一次）

1. 開 <https://discord.com/developers/applications> → **New Application**
2. 左邊 **Bot** → **Reset Token** → 複製 Token（不要給別人）
3. 左邊 **OAuth2** → **URL Generator**：
   - Scopes 勾 `bot`
   - Bot Permissions 勾 `View Channels`、`Send Messages`
4. 開啟下面產生的網址，把 Bot 邀請進伺服器（你要有該伺服器的「管理伺服器」權限）

## 2. 安裝與執行

需要 Python 3.9 以上（Windows 安裝時勾選 **Add Python to PATH**）。

```
pip install -r requirements.txt
python sender.py
```

## 3. 使用

1. 貼上 Token → **連線**（也可以先設環境變數 `DISCORD_TOKEN`）
2. 選伺服器
3. 點選要發的頻道（可複選）
4. 輸入訊息、間隔（最少 10 秒）、次數（0 = 不限）
5. **開始發送**；按開始後會立刻發第一次

- 視窗要開著、電腦不能睡眠，才會持續發送。
- 發送中修改內容或頻道，要停止再開始才會生效。
- 除了 Token 以外的設定會存在 `settings.json`，下次自動帶入。
- 清單只列出 Bot 看得到而且能發言的文字頻道。
