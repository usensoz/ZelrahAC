package dev.zelrah.anticheat;

import dev.zelrah.anticheat.alert.AlertManager;
import dev.zelrah.anticheat.api.*;
import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.command.ZelrahCommand;
import dev.zelrah.anticheat.command.MuteCommand;
import dev.zelrah.anticheat.chat.ChatSecurityService;
import dev.zelrah.anticheat.config.*;
import dev.zelrah.anticheat.data.*;
import dev.zelrah.anticheat.evidence.EvidenceService;
import dev.zelrah.anticheat.exemption.ExemptionManager;
import dev.zelrah.anticheat.message.MessageService;
import dev.zelrah.anticheat.metrics.CheckProfiler;
import dev.zelrah.anticheat.integration.combatlogx.CombatLogXIntegration;
import dev.zelrah.anticheat.moderation.*;
import dev.zelrah.anticheat.packet.*;
import dev.zelrah.anticheat.platform.*;
import dev.zelrah.anticheat.punishment.*;
import dev.zelrah.anticheat.promotion.AntiCheatBroadcastService;
import dev.zelrah.anticheat.replay.*;
import dev.zelrah.anticheat.storage.*;
import dev.zelrah.anticheat.webhook.WebhookClient;
import dev.zelrah.anticheat.world.PositionHistoryService;
import dev.zelrah.anticheat.security.PacketFirewallService;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

public final class ZelrahACPlugin extends JavaPlugin {
    private final CheckSettingsRepository checkSettings = new CheckSettingsRepository();
    private final ExemptionManager exemptions = new ExemptionManager();
    private final ViolationService violationService = new ViolationService();
    private final EvidenceService evidence = new EvidenceService();
    private final CheckProfiler profiler = new CheckProfiler();
    private final PositionHistoryService positions = new PositionHistoryService();
    private final ReplayService replays = new ReplayService();
    private final WebhookClient webhook = new WebhookClient();
    private final PacketFirewallService firewall = new PacketFirewallService();
    private final ChatSecurityService chatSecurity = new ChatSecurityService();
    private ConfigurationManager configuration;
    private MessageService messages;
    private PlayerSessionManager sessions;
    private PacketPipeline pipeline;
    private SequenceProvider sequences;
    private PacketEventsAdapter packetAdapter;
    private PlayerStateListener playerListener;
    private AlertManager alerts;
    private PunishmentManager punishments;
    private ViolationRepository repository = new NoopViolationRepository();
    private ModerationRepository moderationRepository = new NoopModerationRepository();
    private ModerationService moderation;
    private ModerationAnnouncementService moderationAnnouncements;
    private AntiCheatBroadcastService antiCheatBroadcasts;
    private CombatLogXIntegration combatLogX;
    private DatabaseMaintenance databaseMaintenance;
    private ReplayPlaybackManager replayPlayback;
    private ServerTickMonitor tickMonitor;
    private ZelrahACApi api;
    private volatile boolean shuttingDown;

    @Override
    public void onEnable() {
        shuttingDown = false;
        configuration = new ConfigurationManager(this, checkSettings);
        RuntimeConfig runtime = configuration.load();
        messages = new MessageService(configuration.messages());
        SessionServices services = new SessionServices(exemptions, violationService, evidence, profiler, positions, firewall);
        sessions = new PlayerSessionManager(services, new DefaultCheckFactory(checkSettings));
        pipeline = new PacketPipeline(sessions);
        sequences = new SequenceProvider();
        alerts = new AlertManager((viewerId, text) -> runMain(() -> {
            Player viewer = getServer().getPlayer(viewerId);
            if (viewer != null) viewer.sendMessage(messages.render(text));
        }));
        initializeRepository(runtime);
        initializeModeration(runtime);
        moderationAnnouncements = new ModerationAnnouncementService(messages::format,
                this::broadcastModerationAnnouncement, this::executeMain);
        moderation.addApplyListener(moderationAnnouncements);
        antiCheatBroadcasts = new AntiCheatBroadcastService(messages::format,
                this::broadcastModerationAnnouncement);
        combatLogX = new CombatLogXIntegration(this);
        combatLogX.configure(runtime.combatLogX());
        combatLogX.punishmentAuditor((playerId, playerName) -> moderation.recordKick(playerId, playerName,
                "Combat sırasında çıkış cezası (CombatLogX)", "CombatLogX"));
        combatLogX.start();
        punishments = new PunishmentManager(new BukkitPunishmentExecutor(this, sessions, moderation, combatLogX,
                messages::render));
        applyRuntime(runtime);
        violationService.addListener(this::handleViolation);

        packetAdapter = new PacketEventsAdapter(pipeline, sessions, sequences);
        packetAdapter.register();
        playerListener = new PlayerStateListener(sessions, pipeline, sequences);
        getServer().getPluginManager().registerEvents(playerListener, this);
        getServer().getPluginManager().registerEvents(new ModerationListener(this, moderation, chatSecurity), this);
        for (Player player : getServer().getOnlinePlayers()) playerListener.create(player);

        BedrockDetector bedrock = new BedrockDetector(getServer().getPluginManager(), runtime.bedrockPrefix());
        tickMonitor = new ServerTickMonitor(sessions);
        replayPlayback = new ReplayPlaybackManager(this, messages);
        getServer().getScheduler().runTaskTimer(this, tickMonitor, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, new WorldSampler(this, sessions, bedrock), 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, new LatencySynchronizer(this, sessions), 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, replayPlayback, 1L, 1L);
        getServer().getScheduler().runTaskTimerAsynchronously(this,
                () -> moderation.expireDue(Instant.now()), 20L, 400L);
        getServer().getScheduler().runTaskTimer(this, this::tickAntiCheatBroadcasts, 400L, 400L);
        long maintenancePeriod = runtime.retention().cleanupIntervalHours() * 72_000L;
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            databaseMaintenance.cleanup();
            databaseMaintenance.stats();
        }, 1_200L, maintenancePeriod);

        ZelrahCommand command = new ZelrahCommand(this);
        PluginCommand root = getCommand("zelrahac");
        if (root == null) throw new IllegalStateException("zelrahac command missing from plugin.yml");
        root.setExecutor(command);
        root.setTabCompleter(command);
        MuteCommand muteCommand = new MuteCommand(this);
        for (String commandName : new String[] {"mute", "unmute"}) {
            PluginCommand moderationCommand = getCommand(commandName);
            if (moderationCommand == null) throw new IllegalStateException(commandName + " command missing from plugin.yml");
            moderationCommand.setExecutor(muteCommand);
            moderationCommand.setTabCompleter(muteCommand);
        }
        api = new DefaultZelrahACApi(sessions, exemptions, violationService, combatLogX);
        ZelrahACProvider.register(api);
        getLogger().info("ZelrahAC enabled in " + runtime.mode() + " mode with " + new DefaultCheckFactory(checkSettings).createChecks().size() + " checks.");
    }

    private void initializeRepository(RuntimeConfig runtime) {
        File sqlite = new File(getDataFolder(), "zelrahac.db");
        try {
            JdbcViolationRepository jdbc = new JdbcViolationRepository(runtime.database(), sqlite.getAbsolutePath(), getLogger());
            jdbc.start();
            repository = jdbc;
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Database unavailable; violation persistence is disabled", exception);
            repository = new NoopViolationRepository();
        }
        databaseMaintenance = new DatabaseMaintenance(runtime.database(), runtime.retention(), sqlite.getAbsolutePath(), getLogger());
    }

    private void initializeModeration(RuntimeConfig runtime) {
        try {
            File sqlite = new File(getDataFolder(), "zelrahac.db");
            JdbcModerationRepository jdbc = new JdbcModerationRepository(runtime.database(), sqlite.getAbsolutePath(), getLogger());
            jdbc.start();
            moderationRepository = jdbc;
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Database unavailable; moderation persistence is disabled", exception);
            moderationRepository = new NoopModerationRepository();
        }
        moderation = new ModerationService(moderationRepository);
        moderation.load();
    }

    private void handleViolation(Violation violation) {
        if (punishments.mode() != PunishmentMode.LEARNING) alerts.publish(violation);
        repository.save(violation);
        webhook.send(violation).exceptionally(exception -> { getLogger().log(Level.FINE, "Webhook delivery failed", exception); return null; });
        PlayerSession session = sessions.get(violation.playerId());
        if (session == null) return;
        for (Check check : session.checks()) if (check.info().key().equals(violation.check().key())) {
            punishments.handle(violation, check.settings().punishable(), check.settings().setback());
            break;
        }
    }

    public void reloadRuntime() {
        RuntimeConfig runtime = configuration.load();
        messages.reload(configuration.messages());
        applyRuntime(runtime);
        for (PlayerSession session : sessions.all()) for (Check check : session.checks()) {
            check.settings(checkSettings.get(check.info().key()));
        }
    }

    private void applyRuntime(RuntimeConfig runtime) {
        punishments.mode(runtime.mode());
        punishments.configure(runtime.punishmentPlans());
        webhook.endpoint(runtime.webhookUrl());
        exemptions.configure(runtime.exemptionPolicy());
        firewall.configure(runtime.firewall());
        combatLogX.configure(runtime.combatLogX());
        chatSecurity.configure(runtime.chatSecurity());
        moderationAnnouncements.configure(runtime.moderationAnnouncements());
        antiCheatBroadcasts.configure(runtime.antiCheatBroadcasts(), System.nanoTime());
    }

    private void tickAntiCheatBroadcasts() {
        int onlinePlayers = getServer().getOnlinePlayers().size();
        long token = antiCheatBroadcasts.begin(System.nanoTime(), onlinePlayers);
        if (token == AntiCheatBroadcastService.NO_BROADCAST) return;
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            long bannedPlayers = moderationRepository.countDistinctPlayers(
                    PunishmentType.BAN, "ZelrahAC:AntiCheat");
            if (shuttingDown) return;
            runMain(() -> antiCheatBroadcasts.complete(token, bannedPlayers,
                    getServer().getOnlinePlayers().size()));
        });
    }

    public int setCheckEnabled(String input, boolean enabled) {
        String normalized = input.toLowerCase(Locale.ROOT);
        int changed = 0;
        for (String key : checkSettings.snapshot().keySet()) {
            if (key.equals(normalized) || key.startsWith(normalized + '-')) {
                if (checkSettings.setEnabled(key, enabled)) changed++;
            }
        }
        if (changed > 0) for (PlayerSession session : sessions.all()) for (Check check : session.checks()) {
            check.settings(checkSettings.get(check.info().key()));
        }
        return changed;
    }

    private void runMain(Runnable task) {
        if (getServer().isPrimaryThread()) task.run(); else getServer().getScheduler().runTask(this, task);
    }

    public void executeMain(Runnable task) {
        runMain(task);
    }

    private void broadcastModerationAnnouncement(String message) {
        String[] lines = message.split("\\n", -1);
        for (Player player : getServer().getOnlinePlayers()) {
            for (String line : lines) player.sendMessage(line);
        }
    }

    @Override
    public void onDisable() {
        shuttingDown = true;
        getServer().getScheduler().cancelTasks(this);
        if (packetAdapter != null) packetAdapter.unregister();
        if (api != null) ZelrahACProvider.unregister(api);
        if (sessions != null) sessions.clear();
        if (combatLogX != null) combatLogX.close();
        chatSecurity.clear();
        repository.close();
        moderationRepository.close();
        webhook.close();
    }

    public MessageService messages() { return messages; }
    public PlayerSessionManager sessions() { return sessions; }
    public AlertManager alerts() { return alerts; }
    public PunishmentManager punishments() { return punishments; }
    public EvidenceService evidence() { return evidence; }
    public ReplayService replays() { return replays; }
    public ReplayPlaybackManager replayPlayback() { return replayPlayback; }
    public ExemptionManager exemptions() { return exemptions; }
    public ViolationRepository repository() { return repository; }
    public CheckProfiler profiler() { return profiler; }
    public ServerTickMonitor tickMonitor() { return tickMonitor; }
    public PacketFirewallService firewall() { return firewall; }
    public ModerationService moderation() { return moderation; }
    public CombatLogXIntegration combatLogX() { return combatLogX; }
    public ChatSecurityService chatSecurity() { return chatSecurity; }
    public DatabaseMaintenance databaseMaintenance() { return databaseMaintenance; }
}
