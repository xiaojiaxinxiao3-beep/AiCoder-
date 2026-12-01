# AiCoder 光污染（`light-pollution/`）

Meteor Client 的 addon，**Minecraft 1.21.11**。五個模組都只負責畫東西，不改任何遊戲行為，也不送任何封包。
產出 `build/libs/AiCoder光污染-1.21.11.jar`，模組在 Meteor 的 **Lights** 分類。

這個專案是直接對著 1.21.11（Yarn 名稱）寫的，**不是** `mc-1.21.11/port.py` 產生的，也沒有 26.3 版。

## 模組

| 模組 | 做什麼 | 主要設定 |
|---|---|---|
| Jump Ring | 自己跳起來時，從起跳點往外擴散一圈光。預設 `Blocks`：地面切成很多小方塊（`block-size`，預設 0.25 格，越小越圓），波經過的每一小格各浮起一片半透明薄板（波峰最高），從腳下那幾格開始，格與格之間留縫；`Square`／`Circle` 是一整個方框或圓框，地上一條帶子加一道矮牆 | 兩個顏色、`radius`、`shape`、`block-size`、`height`、`thickness`、`duration`、`intensity` |
| Meteor Orbit | 光點繞著自己轉，後面拖著流星尾巴。所有光點在同一個（稍微傾斜、慢慢轉向的）圓上等距排列，站著不動時永遠對稱；每個光點的圓心是「延遲跟著你」的，所以加速時會被甩在後面再追上來。畫在世界裡，第一人稱與第三人稱都看得到 | `count`（1～8）、每個光點的頭／尾兩個顏色、`radius`、`speed`、`size`、`tail`、`drag`、`intensity` |
| Hit Wave | 每打到一下，從目標身上擴散一個圓形光圈。朝出手方向的那一側又亮又厚、還多一道往外的刀鋒和一片立起來的弧形光幕（從側面看才不會只剩一條線），繞到後面逐漸變細變淡；外緣銳利、內緣柔和 | 兩個顏色、`radius`、`thickness`、`duration`、`tilt`、`only-players`、`intensity` |
| Drag Trail | 在箱子、物品欄等畫面裡，游標上拿著物品時後面拖一條流星尾巴 | 兩個顏色、`length`、`width`、`intensity` |
| Totem Soul | 有玩家爆圖騰時，在原地留下一個和那一瞬間同樣姿勢的身形，內部填滿毛玻璃，往上飄並慢慢消散。只畫身體，不畫手上的物品、裝備和名牌 | 填色、邊線色、`opacity`、`duration`、`rise`、`motes`、`vanilla-particles`（關掉就不顯示原版的綠黃圖騰粒子）、`self`、`through-walls` |

`intensity`（Totem Soul 是 `opacity`）就是顏色的濃厚程度：低是淡淡一層，高是實心而且飽和。

## 程式

- `Glow.java`：共用的繪圖。面向鏡頭的柔光圓點（`dot`）、面向鏡頭的絲帶（`ribbon`，流星尾巴）、環的一段帶子（`band`：兩個半徑加上各自的抬升量，半徑相同、抬升不同就是一道牆；`sides` 4 是方框）。`Glow.strength` 是每個模組畫之前設定的濃度倍率
- 世界裡的東西都用 Meteor 的 `Render3DEvent` 畫，用 `event.depthRenderer`（有深度測試，會被方塊擋住）
- **毛玻璃是做出來的樣子，不是真的模糊**：Meteor 的世界渲染只有上色的三角形，沒辦法把後面的畫面模糊掉。做法是乳白的半透明填色、往邊緣淡出、再加一條較亮的細邊
- Totem Soul 用的是 Meteor 自己的 `FakePlayerEntity`＋`WireframeEntityRenderer`（和內建的 Pop Chams 一樣）。姿勢另外複製：`pose`、蹲下、揮手進度，以及走路的步伐（`LimbAnimator` 沒有 setter，用兩次 `updateLimbs` 湊出同樣的速度與相位）。`WireframeEntityRenderer` 寫死用 `event.renderer`（穿牆），所以畫的時候暫時把它換成 `depthRenderer`
- Drag Trail 是唯一需要 mixin 的：`HandledScreenMixin` 掛在 `renderCursorStack` 的開頭（有配方書的畫面——物品欄、工作台、熔爐——自己覆寫了 `render()`，不會經過 `HandledScreen.render`，但都會呼叫這個方法）。形狀是自己實作的 `SimpleGuiElementRenderState`，經 `DrawContextAccessor` 拿到 `GuiRenderState` 後加進去。**GUI 的管線會剔除反向的四邊形**，所以 `quad()` 會先算面積的正負再決定頂點順序

## 建置與測試

- JDK 25 執行 Gradle（編譯目標 Java 21）：`./gradlew build`
- 遊戲內：`./gradlew runClient`，用 `.toggle jump-ring` 之類的指令開關，`.settings <模組> <設定> <值>` 改設定
