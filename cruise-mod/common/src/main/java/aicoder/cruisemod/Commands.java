package aicoder.cruisemod;

import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;

/** The /cruise command. Handled on the client and never sent to the server. */
public final class Commands {
    /** Settings that "/cruise set" may change; the scan's own fields have their own subcommands. */
    private static final String[] SETTINGS = {
        "turnSpeed", "minHeight", "maxHeight", "autoTakeoff", "climbPitch", "minClimbSpeed",
        "fireworkCooldown", "useBaritone", "minElytraDurability", "replenishFireworks"
    };

    private static final double GLIDE_SPEED = 30; // blocks per second, measured

    private Commands() {
    }

    /** @param command what the player typed, without the leading slash. @return true when it was ours */
    public static boolean handle(String command) {
        String[] args = command.trim().split("\\s+");
        if (!args[0].equalsIgnoreCase("cruise")) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return true;

        try {
            run(mc, args);
        } catch (NumberFormatException e) {
            Chat.error(mc, "數字格式不對。輸入 /cruise help 看用法。");
        } catch (Exception e) {
            CruiseMod.LOG.error("/cruise failed", e);
            Chat.error(mc, "指令失敗：" + e);
        }

        return true;
    }

    private static void run(Minecraft mc, String[] args) throws Exception {
        Config config = CruiseMod.config;
        Cruise cruise = CruiseMod.CRUISE;
        String sub = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "toggle";

        switch (sub) {
            case "toggle" -> {
                if (cruise.isActive()) cruise.disable(mc, null);
                else cruise.enable(mc);
            }
            case "on" -> {
                if (!cruise.isActive()) cruise.enable(mc);
            }
            case "off" -> {
                if (cruise.isActive()) cruise.disable(mc, null);
                else Chat.info(mc, "鞘翅巡航本來就是關的。");
            }
            case "help" -> help(mc);
            case "status" -> status(mc);
            case "dir" -> direction(mc, args);
            case "height" -> {
                if (args.length < 4) {
                    Chat.info(mc, "高度範圍：Y " + config.minHeight + "～" + config.top() + "。用法：/cruise height <最低> <最高>");
                    return;
                }

                config.minHeight = Integer.parseInt(args[2]);
                config.maxHeight = Integer.parseInt(args[3]);
                config.save();
                Chat.info(mc, "高度範圍設為 Y " + config.minHeight + "～" + config.top() + "。"
                    + (config.top() != config.maxHeight ? "（最高至少要比最低高 40 格）" : ""));
            }
            case "set" -> set(mc, args);
            case "scan" -> scan(mc, args);
            default -> Chat.error(mc, "不認得「" + sub + "」。輸入 /cruise help 看用法。");
        }
    }

    private static void help(Minecraft mc) {
        String[] lines = {
            "/cruise  開啟或關閉（也可用 on、off）",
            "/cruise status  目前狀態",
            "/cruise dir locked｜free｜<角度>｜north｜south｜east｜west  飛行方向",
            "/cruise height <最低Y> <最高Y>  高度範圍",
            "/cruise set [名稱 值]  其他設定；不加參數列出全部",
            "/cruise scan area <x1> <z1> <x2> <z2>  圈出區域並開始掃圖",
            "/cruise scan pos1｜pos2 [x z]  把目前位置（或指定座標）設為區域的一角",
            "/cruise scan gap <區塊數>  每趟來回的間隔",
            "/cruise scan start｜stop｜resume｜status",
            "/cruise scan after hold｜stop  掃完後盤旋或關閉",
        };

        for (String line : lines) Chat.info(mc, line);
    }

    private static void status(Minecraft mc) {
        Config config = CruiseMod.config;
        Cruise cruise = CruiseMod.CRUISE;

        Chat.info(mc, (cruise.isActive() ? "開啟中，階段：" + cruise.stateName() : "關閉")
            + "；高度 Y " + config.minHeight + "～" + config.top()
            + "；方向 " + describeDirection(config));
        scanStatus(mc);
    }

    private static String describeDirection(Config config) {
        return switch (config.direction) {
            case "yaw" -> "固定角度 " + config.yaw;
            case "free" -> "自由（滑鼠控制）";
            default -> "鎖定開啟時的方向";
        };
    }

    private static void direction(Minecraft mc, String[] args) {
        Config config = CruiseMod.config;

        if (args.length < 3) {
            Chat.info(mc, "方向：" + describeDirection(config) + "。用法：/cruise dir locked｜free｜<角度>｜north｜south｜east｜west");
            return;
        }

        String value = args[2].toLowerCase(Locale.ROOT);
        switch (value) {
            case "locked", "free" -> config.direction = value;
            case "south", "南" -> setYaw(config, 0);
            case "west", "西" -> setYaw(config, 90);
            case "north", "北" -> setYaw(config, 180);
            case "east", "東" -> setYaw(config, -90);
            default -> {
                double yaw = Double.parseDouble(value);
                if (yaw < -180 || yaw > 180) {
                    Chat.error(mc, "角度要在 -180 到 180 之間（0 = 南、90 = 西、±180 = 北、-90 = 東）。");
                    return;
                }
                setYaw(config, yaw);
            }
        }

        config.save();
        Chat.info(mc, "方向設為：" + describeDirection(config)
            + (CruiseMod.CRUISE.scan() != null ? "（掃圖進行中，掃完才會套用）" : ""));
    }

    private static void setYaw(Config config, double yaw) {
        config.direction = "yaw";
        config.yaw = yaw;
    }

    private static void set(Minecraft mc, String[] args) throws Exception {
        Config config = CruiseMod.config;

        if (args.length < 4) {
            StringBuilder all = new StringBuilder("設定：");
            for (String name : SETTINGS) all.append(name).append("=").append(Config.class.getField(name).get(config)).append("  ");
            Chat.info(mc, all.toString().trim());
            Chat.info(mc, "用法：/cruise set <名稱> <值>");
            return;
        }

        Field field = null;
        for (String name : SETTINGS) {
            if (name.equalsIgnoreCase(args[2])) field = Config.class.getField(name);
        }

        if (field == null || Modifier.isStatic(field.getModifiers())) {
            Chat.error(mc, "沒有「" + args[2] + "」這個設定。輸入 /cruise set 看全部。");
            return;
        }

        String value = args[3];
        if (field.getType() == boolean.class) {
            if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                Chat.error(mc, field.getName() + " 只能是 true 或 false。");
                return;
            }
            field.setBoolean(config, Boolean.parseBoolean(value));
        } else if (field.getType() == int.class) {
            field.setInt(config, Integer.parseInt(value));
        } else {
            field.setDouble(config, Double.parseDouble(value));
        }

        // Keep the values the flight logic cannot work with out of the file
        config.turnSpeed = Math.max(0.5, Math.min(20, config.turnSpeed));
        config.climbPitch = Math.max(-90, Math.min(-30, config.climbPitch));
        config.minClimbSpeed = Math.max(0.3, Math.min(1.5, config.minClimbSpeed));
        config.fireworkCooldown = Math.max(5, Math.min(60, config.fireworkCooldown));
        config.minElytraDurability = Math.max(0, config.minElytraDurability);

        config.save();
        Chat.info(mc, field.getName() + " = " + field.get(config));
    }

    // Scan

    private static void scan(Minecraft mc, String[] args) {
        Config config = CruiseMod.config;
        Cruise cruise = CruiseMod.CRUISE;
        String sub = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "status";

        switch (sub) {
            case "area" -> {
                if (args.length < 7) {
                    Chat.error(mc, "用法：/cruise scan area <x1> <z1> <x2> <z2>");
                    return;
                }

                config.scanX1 = Integer.parseInt(args[3]);
                config.scanZ1 = Integer.parseInt(args[4]);
                config.scanX2 = Integer.parseInt(args[5]);
                config.scanZ2 = Integer.parseInt(args[6]);
                config.scanAreaSet = true;
                config.scanLeg = -1;
                config.save();
                startScan(mc, 0);
            }
            case "pos1", "pos2" -> {
                int x = args.length >= 5 ? Integer.parseInt(args[3]) : mc.player.getBlockX();
                int z = args.length >= 5 ? Integer.parseInt(args[4]) : mc.player.getBlockZ();

                if (sub.equals("pos1")) {
                    config.scanX1 = x;
                    config.scanZ1 = z;
                    // A first corner alone is not an area yet: collapse it until pos2 arrives
                    if (!config.scanAreaSet) {
                        config.scanX2 = x;
                        config.scanZ2 = z;
                    }
                } else {
                    config.scanX2 = x;
                    config.scanZ2 = z;
                    config.scanAreaSet = true;
                }

                config.scanLeg = -1;
                config.save();
                Chat.info(mc, "第 " + sub.charAt(3) + " 角設為 " + x + ", " + z + "。"
                    + (config.scanAreaSet ? "區域：" + describeArea(config) + "，輸入 /cruise scan start 開始。" : "再設 pos2。"));
            }
            case "gap" -> {
                if (args.length < 4) {
                    Chat.info(mc, "每趟間隔：" + config.scanGap + " 區塊。用法：/cruise scan gap <區塊數>");
                    return;
                }

                config.scanGap = Math.max(1, Math.min(256, Integer.parseInt(args[3])));
                config.save();
                Chat.info(mc, "每趟間隔設為 " + config.scanGap + " 區塊（" + config.scanGap * 16 + " 格）。" + gapAdvice(mc, config)
                    + (cruise.scan() != null ? " 進行中的掃圖不變，重新 /cruise scan start 才會套用。" : ""));
            }
            case "after" -> {
                if (args.length < 4 || !(args[3].equalsIgnoreCase("hold") || args[3].equalsIgnoreCase("stop"))) {
                    Chat.info(mc, "掃完後：" + (config.afterScan.equals("stop") ? "關閉" : "在終點盤旋") + "。用法：/cruise scan after hold｜stop");
                    return;
                }

                config.afterScan = args[3].toLowerCase(Locale.ROOT);
                config.save();
                Chat.info(mc, "掃完後：" + (config.afterScan.equals("stop") ? "關閉" : "在終點盤旋") + "。");
            }
            case "start" -> startScan(mc, 0);
            case "resume" -> {
                if (config.scanLeg < 0) {
                    Chat.error(mc, "沒有未完成的掃圖。用 /cruise scan start 重新開始。");
                    return;
                }
                startScan(mc, config.scanLeg);
            }
            case "stop" -> {
                if (cruise.scan() == null) {
                    Chat.info(mc, "目前沒有在掃圖。");
                    return;
                }

                cruise.stopScan();
                Chat.info(mc, "掃圖已停止，進度已記住，/cruise scan resume 可以接著掃。"
                    + (cruise.isActive() ? "巡航仍在進行，/cruise off 才會關閉。" : ""));
            }
            case "status" -> scanStatus(mc);
            default -> Chat.error(mc, "不認得「scan " + sub + "」。輸入 /cruise help 看用法。");
        }
    }

    private static void startScan(Minecraft mc, int leg) {
        Config config = CruiseMod.config;
        Cruise cruise = CruiseMod.CRUISE;

        if (!config.scanAreaSet) {
            Chat.error(mc, "還沒圈區域。用 /cruise scan area <x1> <z1> <x2> <z2>，或站在兩個角各下一次 /cruise scan pos1、pos2。");
            return;
        }

        // A resumed scan has to rebuild the same route, so it keeps the corner it started from
        int corner = leg > 0 ? config.scanStartCorner : Scan.nearestCorner(config, mc.player.getX(), mc.player.getZ());
        cruise.startScan(mc, corner, leg);

        Scan scan = cruise.scan();
        double blocks = scan.remaining(mc.player.getX(), mc.player.getZ());
        Chat.info(mc, (leg > 0 ? "接著掃圖：" : "開始掃圖：") + describeArea(config) + "，間隔 " + config.scanGap + " 區塊，共 "
            + scan.passCount() + " 趟，剩約 " + Math.round(blocks) + " 格（約 " + formatTime(blocks / GLIDE_SPEED) + "）。" + gapAdvice(mc, config));

        if (!cruise.isActive()) cruise.enable(mc);
    }

    private static void scanStatus(Minecraft mc) {
        Config config = CruiseMod.config;
        Scan scan = CruiseMod.CRUISE.scan();

        if (!config.scanAreaSet) {
            Chat.info(mc, "掃圖：還沒圈區域。");
        } else if (scan == null) {
            Chat.info(mc, "掃圖：區域 " + describeArea(config) + "，間隔 " + config.scanGap + " 區塊，未進行"
                + (config.scanLeg >= 0 ? "（有未完成的進度，可 /cruise scan resume）" : "") + "。");
        } else if (scan.finished()) {
            Chat.info(mc, "掃圖：已完成 " + describeArea(config) + "。");
        } else {
            double blocks = scan.remaining(mc.player.getX(), mc.player.getZ());
            Chat.info(mc, "掃圖：第 " + scan.pass() + "/" + scan.passCount() + " 趟，剩約 " + Math.round(blocks) + " 格（約 "
                + formatTime(blocks / GLIDE_SPEED) + "）。");
        }
    }

    private static String describeArea(Config config) {
        int width = Math.abs(config.scanX2 - config.scanX1), depth = Math.abs(config.scanZ2 - config.scanZ1);
        return "(" + config.scanX1 + ", " + config.scanZ1 + ") 到 (" + config.scanX2 + ", " + config.scanZ2 + ")，" + width + "×" + depth + " 格";
    }

    /** Whether strips between passes will be left unseen, going by how far this client loads chunks. */
    private static String gapAdvice(Minecraft mc, Config config) {
        int view = Compat.viewDistance(mc);
        return config.scanGap > view * 2
            ? " 你的視距是 " + view + " 區塊，間隔超過 " + view * 2 + " 時每趟中間會留下沒掃到的帶。"
            : "";
    }

    private static String formatTime(double seconds) {
        long minutes = Math.round(seconds / 60);
        return minutes < 1 ? "不到 1 分鐘" : minutes < 60 ? minutes + " 分鐘" : minutes / 60 + " 小時 " + minutes % 60 + " 分鐘";
    }
}
