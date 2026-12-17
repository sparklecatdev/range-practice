package dev.range.practice;

import dev.range.practice.Controls.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringUtils;
import net.minecraft.world.World;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

@Mod(modid = "rangepractice", name = "Range Practice", version = RangePractice.VERSION,
    acceptedMinecraftVersions = "[1.8.9]", clientSideOnly = true)
public final class RangePractice {
    static final String VERSION = "1.6.16";
    final Controls controls = new Controls();
    final UpdateChecker updates = new UpdateChecker();
    SettingsStore store;
    PracticeEngine engine;
    PracticeHud hud;
    PitItems items;
    PitCombat combat;
    PitGameplay pit;
    PitOverlay overlay;
    String status = "";
    long statusUntil;
    FoxtrotPort foxtrot;
    private Minecraft mc;
    private KeyBinding menu;
    private KeyBinding pickPlayer;
    private KeyBinding editHud;
    private PitToolsCommand pitToolsCommand;
    private Field chatInput;
    private boolean chatInputUnavailable;
    private GuiChat completionScreen;
    private String completionText;
    private int completionCursor, completionStart, completionIndex;
    private List<String> completions = Collections.emptyList();
    private KeyBinding lockTarget, pauseCombat;
    private boolean openStreakSettings;
    private boolean updateNoticeShown;
    private Logger log;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        log = event.getModLog();
        store = new SettingsStore(event.getModConfigurationDirectory().toPath().resolve("range-practice"));
        try {
            store.load(controls);
        } catch (IOException error) {
            warn("Couldn't read the saved settings", error);
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        mc = Minecraft.getMinecraft();
        engine = new PracticeEngine(mc, this);
        hud = new PracticeHud(mc, this);
        items = new PitItems(mc, this);
        combat = new PitCombat(mc, this, items);
        pit = new PitGameplay(mc, this);
        overlay = new PitOverlay(mc, this);
        foxtrot = new FoxtrotPort(mc, this);
        menu = new KeyBinding("Open Range Practice", Keyboard.KEY_RBRACKET, "Range Practice");
        pickPlayer = new KeyBinding("Pick Player", Keyboard.KEY_P, "Range Practice");
        ClientRegistry.registerKeyBinding(menu);
        ClientRegistry.registerKeyBinding(pickPlayer);
        editHud = pitKey("Edit Range Practice HUD", Keyboard.KEY_NONE);
        lockTarget = pitKey("Lock Combat Target", Keyboard.KEY_F7);
        pauseCombat = pitKey("Pause Combat Automation", Keyboard.KEY_F8);
        ClientCommandHandler.instance.registerCommand(new CommandBase() {
            @Override
            public String getCommandName() {
                return "autostreak";
            }

            @Override
            public String getCommandUsage(ICommandSender sender) {
                return "/autostreak";
            }

            @Override
            public int getRequiredPermissionLevel() {
                return 0;
            }

            @Override
            public void processCommand(ICommandSender sender, String[] args) throws WrongUsageException {
                if (args.length != 0) {
                    throw new WrongUsageException(getCommandUsage(sender));
                }
                openStreakSettings = true;
            }
        });
        pitToolsCommand = new PitToolsCommand();
        ClientCommandHandler.instance.registerCommand(pitToolsCommand);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(items);
        MinecraftForge.EVENT_BUS.register(pit);
        MinecraftForge.EVENT_BUS.register(overlay);
        if (controls.checkForUpdates) {
            updates.check();
        }
    }

    private final class PitToolsCommand extends CommandBase {
        @Override
        public String getCommandName() {
            return "pittools";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/pittools <spawn|ring|party|follow|lobby|modchat|modchat-command|macro|macro2|macro3|nick|alias|rank|level|prestige|name|chat|friend|enemy|scammers|protect|streaks|clear|confirm|cancel> [value]";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 0;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) throws WrongUsageException {
            if (args.length > 0 && (args[0].equalsIgnoreCase("friend") || args[0].equalsIgnoreCase("enemy"))) {
                foxtrot.relationship(args[0].toLowerCase(Locale.ROOT), args);
            } else if (!engine.inPitWorld()) {
                chat("Join a multiplayer server to use this command.");
            } else if (!pit.configure(args)) {
                throw new WrongUsageException(getCommandUsage(sender));
            }
        }

        @Override
        public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
            if (args.length == 1) {
                List<String> commands = new ArrayList<>(PitGameplay.CLEARABLE);
                Collections.addAll(commands, "modchat", "macro", "macro2", "macro3", "chat", "streaks", "friend", "enemy", "nick", "pres", "clear", "confirm", "cancel");
                return getListOfStringsMatchingLastWord(args, commands);
            }
            String subcommand = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            if (args.length == 2 && subcommand.equals("clear")) {
                return getListOfStringsMatchingLastWord(args, PitGameplay.CLEARABLE);
            }
            if (args.length == 2 && subcommand.equals("name")) {
                return getListOfStringsMatchingLastWord(args, "--color", "clear");
            }
            if (args.length == 3 && subcommand.equals("name") && args[1].equalsIgnoreCase("--color")) {
                return getListOfStringsMatchingLastWord(args, EnumChatFormatting.getValidValues(true, false));
            }
            if (subcommand.equals("friend") || subcommand.equals("enemy")) {
                String saved = controls.pitPreferences.getProperty(subcommand.equals("friend") ? "friends" : "enemies", "");
                Set<String> names = pitPlayerNames(saved);
                if (args.length == 2) {
                    Collections.addAll(names, "add", "remove", "list");
                    return getListOfStringsMatchingLastWord(args, names);
                }
                if (args.length == 3 && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("remove"))) {
                    if (args[1].equalsIgnoreCase("remove")) {
                        names.clear();
                        for (String name : saved.split("[ ,]+")) addCompletionName(names, name);
                    }
                    return getListOfStringsMatchingLastWord(args, names);
                }
            }
            if (args.length == 2 && (subcommand.equals("follow") || subcommand.equals("chat"))) {
                return getListOfStringsMatchingLastWord(args, pitPlayerNames(controls.pitPreferences.getProperty("follow", "")));
            }
            if (args.length >= 2 && (subcommand.equals("party") || subcommand.equals("scammers"))) {
                return completePlayerList(args[args.length - 1],
                    pitPlayerNames(controls.pitPreferences.getProperty(subcommand, "")));
            }
            return null;
        }
    }

    private Set<String> pitPlayerNames(String saved) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (mc.getNetHandler() != null) {
            for (NetworkPlayerInfo player : mc.getNetHandler().getPlayerInfoMap()) {
                if (!engine.hideBots() || !PracticeEngine.simulatedPlayer(player)) {
                    addCompletionName(names, player.getGameProfile().getName());
                }
            }
        }
        for (String name : saved.split("[ ,]+")) addCompletionName(names, name);
        return names;
    }

    private static void addCompletionName(Set<String> names, String name) {
        if (name != null && name.matches("[A-Za-z0-9_]{1,16}")) names.add(name);
    }

    static List<String> completePlayerList(String token, Set<String> names) {
        int start = token.lastIndexOf(',') + 1;
        String prefix = token.substring(0, start);
        String partial = token.substring(start);
        List<String> previous = Arrays.asList(prefix.split(","));
        List<String> suggestions = new ArrayList<>();
        for (String name : names) {
            if (name.regionMatches(true, 0, partial, 0, partial.length())
                && previous.stream().noneMatch(name::equalsIgnoreCase)) {
                suggestions.add(prefix + name);
            }
        }
        return suggestions;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void completePitToolsChat(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!(event.gui instanceof GuiChat) || !Keyboard.getEventKeyState() || Keyboard.getEventKey() != Keyboard.KEY_TAB
            || mc.thePlayer == null || chatInputUnavailable) return;

        try {
            if (chatInput == null) chatInput = ReflectionHelper.findField(GuiChat.class, "inputField", "field_146415_a");
            GuiTextField input = (GuiTextField) chatInput.get(event.gui);
            if (input == null) return;
            String text = input.getText();
            int cursor = input.getCursorPosition();
            String before = text.substring(0, cursor);
            if (!before.regionMatches(true, 0, "/pittools ", 0, 10)) return;
            event.setCanceled(true);

            if (completionScreen != event.gui || cursor != completionCursor || !text.equals(completionText)) {
                String command = before.substring(10);
                String[] args = command.trim().split(" +", -1);
                if (command.endsWith(" ") && !command.trim().isEmpty()) {
                    args = Arrays.copyOf(args, args.length + 1);
                    args[args.length - 1] = "";
                }
                List<String> matches = pitToolsCommand.addTabCompletionOptions(mc.thePlayer, args, null);
                completions = matches == null ? Collections.emptyList() : matches;
                completionScreen = (GuiChat) event.gui;
                completionStart = before.lastIndexOf(' ') + 1;
                completionIndex = GuiChat.isShiftKeyDown() ? 0 : -1;
            }
            if (completions.isEmpty()) return;
            completionIndex = Math.floorMod(completionIndex + (GuiChat.isShiftKeyDown() ? -1 : 1), completions.size());
            int end = text.indexOf(' ', cursor);
            String suggestion = completions.get(completionIndex);
            input.setText(text.substring(0, completionStart) + suggestion + (end < 0 ? "" : text.substring(end)));
            input.setCursorPosition(completionStart + suggestion.length());
            completionText = input.getText();
            completionCursor = input.getCursorPosition();
        } catch (ReflectiveOperationException | RuntimeException error) {
            chatInputUnavailable = true;
            warn("PitTools chat completion unavailable", error);
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (mc.currentScreen != null || mc.thePlayer == null || !mc.inGameHasFocus) {
            return;
        }
        if (engine.inPitWorld() && Keyboard.getEventKeyState()
            && Keyboard.getEventKey() == mc.gameSettings.keyBindDrop.getKeyCode()) {
            suppressInput(Keyboard.getEventKey());
        }
        if (menu.isPressed()) {
            mc.displayGuiScreen(new ConsoleScreen(this));
            return;
        }
        if (editHud.isPressed()) {
            mc.displayGuiScreen(new HudScreen(this, new ConsoleScreen(this)));
            return;
        }
        if (pickPlayer.isPressed() && !Keyboard.isRepeatEvent()) {
            hud.toggleAimedPlayer();
        }
        if (!Keyboard.getEventKeyState()) {
            return;
        }
        int key = Keyboard.getEventKey();
        boolean repeat = Keyboard.isRepeatEvent();
        if (!repeat) {
            handleBind(key);
        }
        if (engine.inPitWorld() && (!repeat || key == mc.gameSettings.keyBindDrop.getKeyCode())) {
            suppressInput(key);
        }
    }

    private static KeyBinding pitKey(String label, int key) {
        KeyBinding binding = new KeyBinding(label, key, "Range Practice");
        ClientRegistry.registerKeyBinding(binding);
        return binding;
    }

    static boolean physical(KeyBinding binding) {
        int key = binding.getKeyCode();
        return key < 0 ? Mouse.isCreated() && key >= -100 && key < Mouse.getButtonCount() - 100
            && Mouse.isButtonDown(key + 100) : Keyboard.isCreated() && key > 0 && key < Keyboard.KEYBOARD_SIZE
            && Keyboard.isKeyDown(key);
    }

    @SubscribeEvent
    public void onGameMouse(MouseEvent event) {
        if (event.button < 0 || mc.currentScreen != null || !mc.inGameHasFocus || !engine.inPitWorld()) {
            return;
        }
        int key = event.button - 100;
        if (event.buttonstate && suppressInput(key)) {
            handleBind(key);
            event.setCanceled(true);
        }
    }

    private boolean suppressInput(int key) {
        KeyBinding attack = mc.gameSettings.keyBindAttack;
        KeyBinding use = mc.gameSettings.keyBindUseItem;
        KeyBinding pick = mc.gameSettings.keyBindPickBlock;
        KeyBinding drop = mc.gameSettings.keyBindDrop;
        boolean camera = overlay.cameraActive();
        if (key == attack.getKeyCode() && (camera || combat.blocksManualAttack())) {
            clearInput(attack);
        } else if (key == use.getKeyCode() && (camera || combat.usePressed())) {
            clearInput(use);
        } else if (camera && key == pick.getKeyCode()) {
            clearInput(pick);
        } else if (key == drop.getKeyCode() && (camera || items.locked(mc.thePlayer.inventory.currentItem)
            || items.protectedDrop(mc.thePlayer.getHeldItem()))) {
            clearInput(drop);
        } else {
            return false;
        }
        return true;
    }

    private static void clearInput(KeyBinding binding) {
        KeyBinding.setKeyBindState(binding.getKeyCode(), false);
        while (binding.isPressed()) {
            // Drain queued presses before the game handles them.
        }
    }

    @SubscribeEvent
    public void onMouse(InputEvent.MouseInputEvent event) {
        if (mc.currentScreen == null && mc.thePlayer != null && mc.inGameHasFocus
            && Mouse.getEventButton() >= 0 && Mouse.getEventButtonState()) {
            handleBind(Mouse.getEventButton() - 100);
        }
    }

    private boolean manualBind(int key, boolean screen) {
        if (key == 0 || items.inventoryInputLocked() || items.cursorNeedsPlacement()) return false;
        for (Module module : Module.values()) {
            if (!module.included() || controls.manualKeys.get(module) != key || controls.locked.get(module)) continue;
            if (screen) return module == Module.INVENTORY_FILL ? !combat.paused() && items.manualFill() : pit.manualScreen(module);
            if (module == Module.INVENTORY_FILL || module == Module.CARE_PACKAGE || module == Module.AUTO_RECONNECT) return false;
            if (!engine.canPlay() || combat.paused() || overlay.cameraActive() || !mc.thePlayer.isEntityAlive()
                || mc.thePlayer.isSpectator()) return false;
            items.scheduleSwap(module, () -> {
                if (combat.paused()) return false;
                switch (module) {
                    case AUTO_CLICKER: KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode()); break;
                    case RIGHT_CLICKER: KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode()); break;
                    case AUTO_SPRINT: mc.thePlayer.setSprinting(true); break;
                    case W_TAP: dev.range.practice.foxtrot.Combat.Wtap.instance.manualTap(); break;
                    case AUTO_OBI: case SCRIPTS: return engine.manual(module);
                    case AUTO_PARTY: case AUTO_MATH: case PARTY_WARPER: case LOBBY_FOLLOW: case FEATHER_SWAP:
                        return pit.manual(module);
                    default: return combat.manual(module);
                }
                return true;
            }, true);
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public void manualScreenKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent() && manualBind(Keyboard.getEventKey(), true))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public void manualScreenMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (Mouse.getEventButton() >= 0 && Mouse.getEventButtonState() && manualBind(Mouse.getEventButton() - 100, true))
            event.setCanceled(true);
    }

    private void handleBind(int key) {
        if (key == 0) return;
        if (engine.inPitWorld() && mc.thePlayer.isEntityAlive() && !overlay.cameraActive()) {
            if (key == controls.venomPanicKey) {
                combat.requestVenomRestore();
                return;
            }
            if (key == lockTarget.getKeyCode()) {
                engine.toggleTargetLock();
                return;
            }
            if (key == pauseCombat.getKeyCode()) {
                combat.togglePause();
                return;
            }
        }
        if (manualBind(key, false)) return;
        for (Module module : Module.values()) {
            if (!module.included() || controls.keys.get(module) != key
                || (!engine.canPlay() && module.page != Controls.Page.RENDER)) {
                continue;
            }
            if (module == Module.INVENTORY_SWAP) {
                engine.inventorySwap();
            } else if (module == Module.CHAT_MACRO || module == Module.CHAT_MACRO_TWO || module == Module.CHAT_MACRO_THREE) {
                if (controls.active(module)) pit.runMacro(module);
            } else if (module == Module.VENOM_SWAP && controls.manualVenom()) {
                if (engine.inPitWorld() && !overlay.cameraActive() && controls.active(module) && !controls.locked.get(module)) {
                    items.scheduleSwap(module, () -> engine.inPitWorld() && !controls.locked.get(module)
                        && controls.manualVenom() && combat.cycleVenom());
                }
            } else if (module == Module.ARMA_SWAP || module == Module.PANT_SWAP || module == Module.SWORD_SWAP
                || module == Module.DARK_SWAP) {
                if (engine.inPitWorld() && !overlay.cameraActive() && controls.active(module) && !controls.locked.get(module)) {
                    items.scheduleSwap(module, () -> engine.inPitWorld() && !controls.locked.get(module) && combat.action(module));
                }
            } else {
                toggle(module, true);
            }
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        combat.syncWorld();
        if (event.phase == TickEvent.Phase.START) foxtrot.sync();
        if (event.phase == TickEvent.Phase.START) {
            items.beginTick();
            combat.prepareInput();
            if (overlay.cameraActive()) {
                clearInput(mc.gameSettings.keyBindAttack);
                clearInput(mc.gameSettings.keyBindUseItem);
            }
        } else {
            if (!updateNoticeShown && controls.checkForUpdates && mc.thePlayer != null) {
                String tag = updates.result().tag;
                if (tag != null) {
                    chat("Range Practice " + tag + " is available. Open Settings to view the release.");
                    updateNoticeShown = true;
                }
            }
            combat.finishInput();
            items.finishTick();
            if (openStreakSettings && !items.inventoryInputLocked() && !items.cursorNeedsPlacement()) {
                openStreakSettings = false;
                if (mc.thePlayer != null) {
                    mc.displayGuiScreen(new ConsoleScreen(this, Module.AUTO_STREAK));
                }
            }
            overlay.tick();
            pit.tick();
            engine.tick();
            hud.invalidate();
        }
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (event.entityPlayer != mc.thePlayer || !engine.inPitWorld()) return;
        if (overlay.cameraActive() || combat.blocks(event.target)) {
            event.setCanceled(true);
        } else if (!event.isCanceled()) {
            combat.attack(event.target);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void recordHudAttack(AttackEntityEvent event) {
        if (event.entityPlayer == mc.thePlayer && !event.isCanceled() && !overlay.cameraActive()
            && event.target instanceof EntityPlayer) {
            hud.recordCombat((EntityPlayer) event.target);
        }
    }

    @SubscribeEvent
    public void onKill(LivingDeathEvent event) {
        if (event.entityLiving.worldObj.isRemote || !(event.entityLiving instanceof IMob)
            || !(event.source.getEntity() instanceof EntityPlayerMP)) {
            return;
        }
        UUID attacker = event.source.getEntity().getUniqueID();
        World clientWorld = mc.theWorld;
        mc.addScheduledTask(() -> engine.recordKill(attacker, clientWorld));
    }

    @SubscribeEvent
    public void onPitChat(ClientChatReceivedEvent event) {
        if (engine.inPitWorld()) {
            String line = StringUtils.stripControlCodes(event.message.getUnformattedText()).trim();
            if (event.type != 2) {
                engine.recordPitMessage(line);
            }
            pit.message(line, event.type, event.message);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void displayPitChat(ClientChatReceivedEvent event) {
        if (engine.inPitWorld()) event.message = pit.maskChat(event.message);
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL && mc.thePlayer != null
            && (mc.currentScreen == null || mc.currentScreen instanceof GuiChat
                || mc.currentScreen instanceof ConsoleScreen || mc.currentScreen instanceof AccentPickerScreen)
            && !mc.gameSettings.hideGUI) {
            hud.draw(event.resolution.getScaledWidth(), event.resolution.getScaledHeight(), null, null);
        }
    }

    void toggle(Module module, boolean fromKey) {
        if (!module.included()) return;
        if (!controls.toggle(module)) {
            notice(module.label + " is locked");
            return;
        }
        String message = module.label + (controls.enabled.get(module) ? " enabled" : " disabled");
        if (controls.enabled.get(module) && !controls.configuredOn(module)) {
            message += "  |  Enable " + module.parent.label;
        }
        notice(message);
        if (fromKey && controls.chat) {
            chat(message);
        }
        save();
    }

    boolean isMenuKey(int key) {
        return key == menuKey();
    }

    String reservedKey(int key, boolean bindingVenomPanic) {
        if (isMenuKey(key)) return "Open Range Practice";
        if (key == pickPlayer.getKeyCode()) return "Pick Player";
        if (key != 0 && key == editHud.getKeyCode()) return "Edit Range Practice HUD";
        if (key == lockTarget.getKeyCode()) return "Lock Combat Target";
        if (key == pauseCombat.getKeyCode()) return "Pause Combat Automation";
        if (!bindingVenomPanic && key != 0 && key == controls.venomPanicKey) return "Venom Panic Restore";
        return null;
    }

    int menuKey() {
        return menu.getKeyCode();
    }

    void chat(String message) {
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("§3[Range] §r" + message));
        }
    }

    void chat(IChatComponent message) {
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("§3[Range] §r").appendSibling(message));
        }
    }

    void notice(String message) {
        status = message;
        statusUntil = System.currentTimeMillis() + 4200;
    }

    void save() {
        hud.invalidate();
        try {
            store.save(controls);
        } catch (IOException error) {
            warn("Couldn't save settings", error);
        }
    }

    void warn(String message, Exception error) {
        log.warn(message, error);
        notice(message);
    }
}
