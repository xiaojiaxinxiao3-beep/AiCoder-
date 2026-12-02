# AiCoder 光污染（`light-pollution/`）

Meteor Client 的 addon，**Minecraft 1.21.11**。十一個模組都只負責畫東西，不改任何遊戲行為，也不送任何封包。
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
| Sky Aurora | 天空出現極光：長長的光幕掛在頭頂，下緣最亮、往上淡出，上面有會沿著光幕移動的直條射線，光幕本身也會慢慢擺動。開著時把原版的雲關掉，並且**直接改天空本身**：不論白天晚上，天空都變成兩個顏色的深色調、星星也留著，所以中午一樣看得到極光 | 兩個顏色、`curtains`（幾道）、`altitude`、`height`、`speed`、`hide-clouds`、`change-sky`、`sky-darkness`、`stars`、`intensity` |
| Color Haze | 遠處罩上一層有顏色的光霧，霧裡有飄動的光點。光點只存在於遠處，走近就淡掉。遊戲本身的霧色也會改成兩色的混合（`change-fog`） | 兩個顏色、`change-fog`、`fog-brightness`、`start`（從多遠開始）、`haze`（霧的強度，0 只留光點）、`motes`（光點數量，0 只留霧）、`mote-size`、`intensity` |
| Place Shrink | 自己放下方塊時（別人放的不會顯示），那一格出現一個填滿的方形箱子，往中心慢慢縮小到消失。一律是完整方塊大小的方形，放半磚、柵欄也一樣（超出方塊沒關係） | 填色、邊線色、`shrink-speed`、`edges`、`through-walls`、`intensity` |
| Break Grow | 相反：挖方塊時，箱子從中心隨挖掘進度變大，長到方塊大小的那一刻就是方塊破掉的時候，接著向外彈開消失。預設把原版的裂痕蓋掉。別的玩家在挖的方塊也會顯示（`others`） | 填色、邊線色、`pop-speed`、`edges`、`hide-cracks`、`others`、`through-walls`、`intensity` |
| Hit Box | 打到玩家時，對方的碰撞箱以毛玻璃的樣子出現（腳邊一個顏色、往頭頂漸變成另一個），再慢慢淡掉。淡掉的過程中箱子跟著對方移動 | 兩個顏色、`fade-speed`、`edges`、`only-players`、`through-walls`、`intensity` |
| Mace Wave | **取代原版的重錘重擊效果**：遊戲原本會噴方塊碎屑的那一刻（下落中用重錘打中），改成從目標腳下沿著地面擴散一個大光圈（平行地面，後面跟著兩圈較淡的漣漪），範圍比 Hit Wave 大。不是重擊的重錘攻擊原版沒有碎屑，這裡也不會有光圈 | 兩個顏色、`radius`（預設 5.5，Hit Wave 是 2.2）、`thickness`、`duration`、`hide-particles`、`intensity` |

`intensity`（Totem Soul 是 `opacity`）就是顏色的濃厚程度：低是淡淡一層，高是實心而且飽和。

## 程式

- `Glow.java`：共用的繪圖。面向鏡頭的柔光圓點（`dot`）、面向鏡頭的絲帶（`ribbon`，流星尾巴）、環的一段帶子（`band`：兩個半徑加上各自的抬升量，半徑相同、抬升不同就是一道牆；`sides` 4 是方框）。`Glow.strength` 是每個模組畫之前設定的濃度倍率
- 世界裡的東西都用 Meteor 的 `Render3DEvent` 畫，用 `event.depthRenderer`（有深度測試，會被方塊擋住）
- **毛玻璃是做出來的樣子，不是真的模糊**：Meteor 的世界渲染只有上色的三角形，沒辦法把後面的畫面模糊掉。做法是乳白的半透明填色、往邊緣淡出、再加一條較亮的細邊
- Sky Aurora：光幕是跟著鏡頭走的（像天空一樣，走不到它底下），距離由 `gameRenderer.getFarPlaneDistance()` 決定，所以渲染距離很小時極光也會比較近、比較矮。關雲用 `GameOptionsMixin`：`getCloudRenderModeValue()` 在模組開著時回傳 `OFF`，不改玩家存檔裡的設定
- Color Haze：霧是鏡頭周圍五圈半透明的圓筒牆，一圈比一圈遠；越遠的東西要透過越多圈才看得到，所以顏色越濃。這幾圈牆是疊在遊戲的霧上面的，兩色的變化靠它；遊戲自己的霧色另外由 `change-fog` 改成兩色的平均。光點放在一個會在各方向重複的盒子裡（位置由編號算出，不用記狀態），所以走到哪裡周圍都有
- 改環境本身的部分集中在 `Environment.java`，由三個 mixin 每幀來問：`SkyRenderingMixin`（`updateRenderState` 結尾改 `skyColor` 與 `starBrightness`）、`FogRendererMixin`（`getFogColor` 回傳時換掉；地平線和天空底色用的也是這個顏色，所以只開極光時霧色也要跟著變深，否則世界邊緣會留一圈淺色）、`GameOptionsMixin`（關雲）。光霧開著時霧色聽它的，否則聽極光的。Meteor 內建的 Ambience 模組改的是同樣的地方，兩邊同時開會互相蓋
- Place Shrink／Break Grow：用 Meteor 的 `PlaceBlockEvent`／`BreakBlockEvent`，挖掘進度讀 Meteor 自己的 `ClientPlayerInteractionManagerAccessor`（每 tick 才更新一次，畫的時候做平滑）。別人的挖掘讀 `WorldRendererAccessor.meteor$getBlockBreakingInfos()`（伺服器只給 0～9 十個階段，所以箱子是一階一階長、中間做平滑；項目消失而且那格變成空氣就當成破掉）。裂痕由 `BlockRenderManagerMixin` 在 `renderDamage` 開頭取消（別的玩家挖出來的裂痕也一起不見）。兩個都預設 `through-walls`：箱子大部分時間在方塊裡面，有深度測試就看不到。**第一版照方塊的真實形狀畫，使用者說很奇怪，改成一律方形**
- Mace Wave：`ParticleUtilMixin` 掛在 `ParticleUtil.spawnSmashAttackParticles` 的開頭——遊戲收到伺服器的重擊事件、要噴碎屑時就是呼叫它。在那裡加一個光圈（位置是目標腳下那格的頂面），`hide-particles` 開著就取消原本的碎屑。所以誰的重擊都會有（事件裡只有位置，不知道是誰打的），沒有重擊就什麼都沒有。**第一版是「每一下重錘攻擊都出光圈，再用 1.2 秒的窗口擋粒子」，使用者說要的是取代原本的效果，不要改回去**
- Totem Soul 用的是 Meteor 自己的 `FakePlayerEntity`＋`WireframeEntityRenderer`（和內建的 Pop Chams 一樣）。姿勢另外複製：`pose`、蹲下、揮手進度，以及走路的步伐（`LimbAnimator` 沒有 setter，用兩次 `updateLimbs` 湊出同樣的速度與相位）。`WireframeEntityRenderer` 寫死用 `event.renderer`（穿牆），所以畫的時候暫時把它換成 `depthRenderer`
- Drag Trail 是唯一需要 mixin 的：`HandledScreenMixin` 掛在 `renderCursorStack` 的開頭（有配方書的畫面——物品欄、工作台、熔爐——自己覆寫了 `render()`，不會經過 `HandledScreen.render`，但都會呼叫這個方法）。形狀是自己實作的 `SimpleGuiElementRenderState`，經 `DrawContextAccessor` 拿到 `GuiRenderState` 後加進去。**GUI 的管線會剔除反向的四邊形**，所以 `quad()` 會先算面積的正負再決定頂點順序

## 建置與測試

- JDK 25 執行 Gradle（編譯目標 Java 21）：`./gradlew build`
- 遊戲內：`./gradlew runClient`，用 `.toggle jump-ring` 之類的指令開關，`.settings <模組> <設定> <值>` 改設定
