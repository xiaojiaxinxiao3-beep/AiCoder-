# AiCoder client

Meteor Client addon（Minecraft 26.3）。目前只包含一個賽博龐克風格的 GUI 主題，會直接取代 Meteor 預設主題。

![preview](design/cyber-gui-still.png)

## 建置

需要 JDK 25。

```
./gradlew build
```

產物在 `build/libs/aicoder-client-<version>.jar`，和 Meteor Client 一起放進 `mods/` 即可。

## 使用

- 點模組列：選取，右欄顯示設定
- 點六角形，或對模組列按右鍵：開關模組
- `Ctrl+F`：搜尋模組與設定
- 建議開啟 Meteor 的 **Blur** 模組，玻璃視窗後方會有模糊效果
- 顏色、背景壓暗程度、資料雨與光點都可以在 GUI 分頁調整

同一時間只能安裝一個取代 Meteor 主題的 addon。啟動時 log 會出現一筆
`Theme with the name 'Meteor' has already been added.`，這是取代主題時的正常訊息。

設計稿與實作說明見 `CLAUDE.md` 與 `design/`。

---

# AiCoder 地球科學（`earth-science/`）

第二個獨立的 Meteor addon，產出 `AiCoder地球科學.jar`。內含十個可以來回切換的 GUI 主題：

| # | 主題 | # | 主題 |
|---|---|---|---|
| 01 | 地層 Strata | 06 | 大氣 Atmosphere |
| 02 | 火山 Magma | 07 | 地震儀 Seismograph |
| 03 | 冰河 Glacier | 08 | 礦物晶體 Geode |
| 04 | 深海 Abyss | 09 | 衛星地球 Orbit |
| 05 | 地形圖 Topography | 10 | 琥珀化石 Amber |

## 建置

```
cd earth-science
./gradlew build
```

產物在 `earth-science/build/libs/AiCoder地球科學.jar`。檔名含中文，建置時的系統語系要是 UTF-8
（例如 `LC_ALL=C.UTF-8`），否則 Gradle 寫不出這個檔名。

## 切換主題

- Modules 視窗標題列右側的 `◀ 03/10 ▶`：上一個／下一個主題，會循環
- 或在 GUI 分頁的「Theme」下拉選單直接選（名稱為 `AiCoder 01 Strata` … `AiCoder 10 Amber`）
- 第一次安裝會自動切到 01 地層；Meteor 原本的主題仍在下拉選單裡
- 每個主題的顏色各自存檔，GUI 分頁的「Backdrop Opacity」可調整背景遮住遊戲畫面的程度（0 = 關閉背景）

操作方式和賽博龐克主題相同：點模組列選取、點開關圖示或按右鍵開關模組、`Ctrl+F` 搜尋。

主題的中文名稱只有在關閉 Config 的「Custom Font」時才會顯示在標題列（Meteor 的自訂字型沒有中文字）。

---

# AiCoder 液態玻璃（`liquid-glass/`）

第三個獨立的 Meteor addon，產出 `AiCoder液態玻璃.jar`：圓角玻璃視窗，兩種顏色由左上漸層到右下。

```
cd liquid-glass
./gradlew build      # 系統語系要是 UTF-8，產物在 build/libs/AiCoder液態玻璃.jar
```

在 GUI 分頁最下方的 **Liquid Glass** 區塊調整：

| 設定 | 作用 |
|---|---|
| Color | 開＝用下面兩個顏色上色；關＝沒有顏色的透明玻璃 |
| Color 1 / Color 2 | 玻璃左上／右下的顏色 |
| Glass Opacity | 玻璃的實心程度，越低越透 |
| Liquid Motion | 玻璃內緩慢流動的光斑 |
| Auto Blur | 開啟 GUI 時自動打開 Meteor 的 Blur 模組，讓玻璃後方的畫面變模糊 |
| Backdrop Dim | 遊戲畫面壓暗的程度 |

主題名稱是 `AiCoder Glass`，第一次安裝會自動選用；Meteor 原本的主題仍在 Theme 下拉選單裡。
操作方式和另外兩個 addon 相同：點模組列選取、點圓形開關或按右鍵開關模組、`Ctrl+F` 搜尋。

---

# AiCoder 多欄賽博龐克（`columns/`）

第四個獨立的 Meteor addon，產出 `AiCoder多欄賽博龐克.jar`：沿用 Meteor 原本「每個分類一欄、左右並排」的版面，換成賽博龐克外觀，並加上開關音效。

```
cd columns
./gradlew build      # 系統語系要是 UTF-8，產物在 build/libs/AiCoder多欄賽博龐克.jar
```

- 左鍵點模組＝開關（開是上升的合成音、關是下降的），右鍵＝開啟該模組的設定視窗
- 滑鼠停在模組上會在旁邊出現說明卡：名稱、說明、編號與開關狀態
- 多了一個青色的 **AICODER** 分類欄，目前裡面沒有模組
- 放不下的視窗（Search、Favorites）會排到最短那一欄的下面；欄位都可以拖曳，位置會記住
- GUI 分頁的 **Cyber** 區塊可以關掉音效（Toggle Sound）或調音量（Sound Volume），也能調背景壓暗、資料雨、光點

這個主題和第一個「賽博龐克」一樣是**取代** Meteor 原本的主題，兩個不能同時安裝。

---

# AiCoder 液態玻璃直立式（`glass-columns/`）

第五個獨立的 Meteor addon，產出 `AiCoder液態玻璃直立式.jar`：液態玻璃的外觀，配上「每個分類一欄」的直立式版面，開關模組時有水滴落在玻璃上的音效。

```
cd glass-columns
./gradlew build      # 系統語系要是 UTF-8，產物在 build/libs/AiCoder液態玻璃直立式.jar
```

- 左鍵點模組＝開關（開是往上的水滴聲、關是往下的），右鍵＝開啟該模組的設定視窗
- 滑鼠移到模組上會有一聲輕敲玻璃的聲音，每個模組的音高略有不同；可用 Hover Sound 關掉
- 滑鼠停在模組上會在旁邊出現說明卡
- 顏色、透明度、音效開關與音量都在 GUI 分頁的 **Liquid Glass** 區塊，和原本的液態玻璃相同，多了 Toggle Sound 與 Sound Volume
- 主題名稱是 `AiCoder Glass Columns`，可以和原本的液態玻璃一起安裝，在 Theme 下拉選單切換

---

# AiCoder 鞘翅巡航（`elytra-cruise/`）

第六個獨立的 Meteor addon，產出 `AiCoder鞘翅巡航.jar`。這個不是主題，而是一個模組 **Elytra Cruise**（在 Movement 分類）：
自動起飛、用煙火爬到你設定的高度，之後改用「pitch 40」上下擺動視角的滑翔法前進，巡航時不耗煙火。

```
cd elytra-cruise
./gradlew build      # 系統語系要是 UTF-8，產物在 build/libs/AiCoder鞘翅巡航.jar
```

- 穿好鞘翅、快捷列或背包放煙火，啟用模組（或聊天欄輸入 `.toggle elytra-cruise`）即可
- **高度範圍自己選**：`Min Height`（最低高度）與 `Max Height`（最高高度）直接填 Y 座標，預設 320～360，也就是整段都在主世界建築上限（319）以上。飛行中改了會立刻套用
  - 兩者至少要差 40 格（差太少速度不夠拉回來），填得比較近時會自動當成 `Min Height + 40`
  - 不會低於 `Min Height`；往上拉的慣性會超過 `Max Height` 一些
- 實測（26.3 原版伺服器、主世界）：從地面爬到 Y 360 約用 10 發煙火；巡航時 0 發。設 320～360 時實際在 Y 321～387 來回，設 400～480 時在 401～493，速度約 30 格／秒
- **Direction Mode**：`Locked` 鎖住啟用當下的方向；`Custom` 照 `Yaw` 設定飛（0 = 南、90 = 西、±180 = 北、-90 = 東），飛行中改了立刻轉向；`Free` 自己用滑鼠轉
- 高度掉到 `Min Height` 以下 20 格會自動用煙火補回去；落地後會自動再起飛（可用 Auto Takeoff 關掉）
- 頭頂有遮蔽時：有裝 Baritone 會先走到最近的空曠處再起飛（Use Baritone）；沒裝就提示並直接嘗試。連續 3 次起飛失敗會自動關閉，避免浪費煙火
- 鞘翅耐久低於 Min Elytra Durability、或煙火用完，模組會自動關閉
- 只有 Minecraft 26.3 版，沒有 1.21.11 版

---

# AiCoder 鞘翅巡航獨立版（`cruise-mod/`）

和上面的鞘翅巡航是同一套飛行方式，但**不需要 Meteor Client，也不需要 Fabric API**，只裝 Fabric Loader 就能用；另外多了**掃圖**功能。
有 Minecraft **26.3、26.2、1.21.11** 三個版本，產出 `AiCoder鞘翅巡航獨立版-<版本>.jar`。

```
cd cruise-mod/mc-26.3      # 或 mc-26.2、mc-1.21.11
./gradlew build            # 系統語系要是 UTF-8，產物在 build/libs/
```

全部用聊天欄的 `/cruise` 指令操作（指令只在自己的客戶端處理，不會送到伺服器），設定存在 `config/aicoder-cruise.json`。

| 指令 | 作用 |
|---|---|
| `/cruise` | 開啟或關閉（也可用 `on`、`off`） |
| `/cruise status` | 目前狀態 |
| `/cruise dir locked｜free｜<角度>｜north｜south｜east｜west` | 飛行方向 |
| `/cruise height <最低Y> <最高Y>` | 高度範圍，預設 320～360 |
| `/cruise set [名稱 值]` | 其他設定；不加參數會列出全部 |
| `/cruise help` | 指令列表 |

## 掃圖（搭配 Xaero 的小地圖／世界地圖）

圈一個矩形區域，它會在上空來回飛過整個區域，Xaero 的世界地圖就會把飛過的地方記錄下來。

| 指令 | 作用 |
|---|---|
| `/cruise scan area <x1> <z1> <x2> <z2>` | 用兩個對角的座標圈出區域，並**立刻開始掃** |
| `/cruise scan pos1`、`/cruise scan pos2` | 把目前站的位置設為區域的一角（後面也可以接 `x z`），設完用 `scan start` 開始 |
| `/cruise scan gap <區塊數>` | 每一趟來回之間的間隔，預設 8 區塊。**間隔越大，兩趟中間沒被掃到的地方越多** |
| `/cruise scan start｜stop｜resume｜status` | 開始、停止、接著上次的進度掃、看進度 |
| `/cruise scan after hold｜stop` | 掃完後在終點上空繞圈等待（預設），或直接關閉 |

- 每一趟能看到的寬度是「視距 × 2」區塊，所以間隔設成不超過視距的兩倍就不會漏；設更大會比較快，但中間會留下沒掃到的帶。開始時聊天欄會提醒
- 沿著區域較長的那一邊來回飛，從離你最近的角落開始；進度會存檔，遊戲重開後 `/cruise scan resume` 可以接著掃
- 實測（三個版本都飛過）：800×400 格、間隔 6 區塊共 5 趟，全程 0 發煙火，高度維持在 Y 320 以上
- 鞘翅每飛 1 秒掉 1 點耐久，沒附魔的鞘翅大約只能飛 7 分鐘；掃大範圍請用有「耐久」附魔的鞘翅。耐久低於 `minElytraDurability`（預設 10）會自動停止

---

# 壁紙（液態玻璃、液態玻璃直立式）

兩個液態玻璃 addon 的面板裡可以顯示一張圖片：圖片以「鋪滿整個畫面」的方式排版，但只有面板內看得到，
所以每一欄像是同一張圖的窗口，面板以外仍然是遊戲畫面。

- 內建一張 `Crimson Scythe`，預設啟用
- 加自己的圖：把 PNG 或 JPG 放進遊戲資料夾的 `meteor-client/aicoder-wallpapers/`（開過一次 GUI 後會自動建立），
  回到 GUI 分頁，在 **Wallpaper** 區塊的下拉選單選它。兩個 addon 共用這個資料夾
- `Wallpaper` 選 `None` 就是沒有圖片的純玻璃
- `Wallpaper Opacity`：圖片的濃淡；`Glass Opacity`（Liquid Glass 區塊）：蓋在圖片上的玻璃顏色有多實

---

# Minecraft 1.21.11 版（`mc-1.21.11/`）

五個 addon 都有 1.21.11 的版本，功能和 26.3 版相同，jar 檔名結尾是 `-1.21.11.jar`。
原始碼由 `mc-1.21.11/port.py` 從 26.3 版轉出，說明見 `mc-1.21.11/README.md`。
