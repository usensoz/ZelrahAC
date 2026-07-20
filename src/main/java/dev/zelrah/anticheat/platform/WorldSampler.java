package dev.zelrah.anticheat.platform;

import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import dev.zelrah.anticheat.packet.Vec3;
import dev.zelrah.anticheat.processor.EnvironmentState;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.plugin.java.JavaPlugin;

public final class WorldSampler implements Runnable {
    private final JavaPlugin plugin;
    private final PlayerSessionManager sessions;
    private final BedrockDetector bedrockDetector;
    private final CompatibilityAccess compatibility = new CompatibilityAccess();
    private long tick;

    public WorldSampler(JavaPlugin plugin, PlayerSessionManager sessions, BedrockDetector bedrockDetector) {
        this.plugin = plugin;
        this.sessions = sessions;
        this.bedrockDetector = bedrockDetector;
    }

    @Override
    public void run() {
        tick++;
        sessions.forEach(session -> {
            Player player = plugin.getServer().getPlayer(session.playerId());
            if (player == null || !player.isOnline()) return;
            double tps = session.latency().current().tps();
            int interval = tps < 15.0 ? 4 : session.latency().current().serverLag() || tps < 18.5 ? 2 : 1;
            if (Math.floorMod(tick + session.entityId(), interval) != 0) return;
            if (!session.bedrockKnown()) session.bedrock(bedrockDetector.isBedrock(player));
            session.flightAllowed(player.getAllowFlight() || player.isFlying());
            session.collision().update(sample(player, session.movement().current().to(), session.bedrock()));
        });
    }

    private EnvironmentState sample(Player player, Vec3 position, boolean bedrock) {
        World world = player.getWorld();
        int blockX = floor(position.x());
        int blockY = floor(position.y());
        int blockZ = floor(position.z());
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;
        boolean loaded = world.isChunkLoaded(chunkX, chunkZ);
        long potions = potionState(player);
        int speed = (int) (potions & 0xFFL);
        int jump = (int) ((potions >>> 8) & 0xFFL);
        int regeneration = (int) ((potions >>> 16) & 0xFFL);
        if (!loaded) return new EnvironmentState(false, true, false, false, false, false, false,
                false, false, false, false, player.isInsideVehicle(), compatibility.isGliding(player),
                compatibility.isRiptiding(player), bedrock, false, false,
                speed, jump, regeneration, 0.1);

        Material feet = world.getBlockAt(blockX, blockY, blockZ).getType();
        Material chest = world.getBlockAt(blockX, blockY + 1, blockZ).getType();
        Material below = world.getBlockAt(blockX, floor(position.y() - 0.06), blockZ).getType();
        boolean ground = isSolid(below)
                || isSolid(world.getBlockAt(floor(position.x() - 0.29), floor(position.y() - 0.06), floor(position.z() - 0.29)).getType())
                || isSolid(world.getBlockAt(floor(position.x() + 0.29), floor(position.y() - 0.06), floor(position.z() + 0.29)).getType());
        boolean liquid = isLiquid(feet) || isLiquid(chest) || isLiquid(below);
        boolean water = isWater(feet) || isWater(chest) || isWater(below);
        boolean lava = isLava(feet) || isLava(chest) || isLava(below);
        boolean web = named(feet, "WEB") || named(chest, "WEB");
        boolean climbable = named(feet, "LADDER") || named(feet, "VINE") || named(feet, "SCAFFOLDING")
                || named(chest, "LADDER") || named(chest, "VINE") || named(chest, "SCAFFOLDING");
        boolean ice = below.name().contains("ICE");
        boolean slime = named(below, "SLIME_BLOCK");
        boolean honey = named(below, "HONEY_BLOCK");
        boolean piston = nearbyNamed(world, blockX, blockY, blockZ, "PISTON");
        boolean horizontalCollision = horizontalCollision(world, position, blockY);
        boolean insideSolid = isSolid(feet) && isSolid(chest);
        return new EnvironmentState(true, ground, liquid, water, lava, web, climbable, ice, slime, honey,
                piston, player.isInsideVehicle(), compatibility.isGliding(player), compatibility.isRiptiding(player),
                bedrock, horizontalCollision, insideSolid, speed, jump, regeneration, 0.1);
    }

    private static boolean horizontalCollision(World world, Vec3 position, int y) {
        int minX = floor(position.x() - 0.31);
        int maxX = floor(position.x() + 0.31);
        int minZ = floor(position.z() - 0.31);
        int maxZ = floor(position.z() + 0.31);
        return solidAt(world, minX, y, floor(position.z())) || solidAt(world, maxX, y, floor(position.z()))
                || solidAt(world, floor(position.x()), y, minZ) || solidAt(world, floor(position.x()), y, maxZ);
    }

    private static boolean solidAt(World world, int x, int y, int z) {
        return isSolid(world.getBlockAt(x, y, z).getType()) || isSolid(world.getBlockAt(x, y + 1, z).getType());
    }

    private static boolean nearbyNamed(World world, int x, int y, int z, String needle) {
        return world.getBlockAt(x, y, z).getType().name().contains(needle)
                || world.getBlockAt(x - 1, y, z).getType().name().contains(needle)
                || world.getBlockAt(x + 1, y, z).getType().name().contains(needle)
                || world.getBlockAt(x, y - 1, z).getType().name().contains(needle)
                || world.getBlockAt(x, y + 1, z).getType().name().contains(needle)
                || world.getBlockAt(x, y, z - 1).getType().name().contains(needle)
                || world.getBlockAt(x, y, z + 1).getType().name().contains(needle);
    }

    private static long potionState(Player player) {
        int speed = 0;
        int jump = 0;
        int regeneration = 0;
        for (PotionEffect effect : player.getActivePotionEffects()) {
            String effectName = effect.getType().getName();
            if (effectName == null) continue;
            int amplifier = Math.min(255, effect.getAmplifier() + 1);
            if (effectName.equalsIgnoreCase("SPEED")) speed = amplifier;
            else if (effectName.equalsIgnoreCase("JUMP")) jump = amplifier;
            else if (effectName.equalsIgnoreCase("REGENERATION")) regeneration = amplifier;
        }
        return speed | (long) jump << 8 | (long) regeneration << 16;
    }

    private static boolean isSolid(Material material) { return material.isSolid(); }
    private static boolean isLiquid(Material material) { return isWater(material) || isLava(material); }
    private static boolean isWater(Material material) { return material.name().contains("WATER"); }
    private static boolean isLava(Material material) { return material.name().contains("LAVA"); }
    private static boolean named(Material material, String name) { return material.name().equals(name); }
    private static int floor(double value) { int integer = (int) value; return value < integer ? integer - 1 : integer; }
}
