package dev.zelrah.anticheat.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.client.*;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;
import dev.zelrah.anticheat.security.PacketCategory;
import dev.zelrah.anticheat.security.PacketFirewall;
import dev.zelrah.anticheat.security.PayloadType;

import java.util.UUID;

public final class PacketEventsAdapter extends PacketListenerAbstract {
    private final PacketPipeline pipeline;
    private final PlayerSessionManager sessions;
    private final SequenceProvider sequences;

    public PacketEventsAdapter(PacketPipeline pipeline, PlayerSessionManager sessions, SequenceProvider sequences) {
        this.pipeline = pipeline;
        this.sessions = sessions;
        this.sequences = sequences;
    }

    public void register() {
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public void unregister() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        UUID playerId = event.getUser().getUUID();
        PlayerSession session = playerId == null ? null : sessions.get(playerId);
        if (session == null) return;
        long now = System.nanoTime();
        PacketTypeCommon type = event.getPacketType();
        boolean movementPacket = WrapperPlayClientPlayerFlying.isFlying(type);
        PacketCategory category = PacketCategory.classify(type.getName(), movementPacket);
        if (session.firewall().inspect(category, now) == PacketFirewall.Decision.DROP) {
            event.setCancelled(true);
            return;
        }
        if (!payloadAllowed(event, type, session, now)) {
            event.setCancelled(true);
            return;
        }
        long sequence = sequences.next(playerId);
        PacketFrame frame = null;
        if (movementPacket) {
            WrapperPlayClientPlayerFlying wrapper = new WrapperPlayClientPlayerFlying(event);
            Location location = wrapper.getLocation();
            PacketKind kind = wrapper.hasPositionChanged() && wrapper.hasRotationChanged() ? PacketKind.MOVE_ROTATION
                    : wrapper.hasPositionChanged() ? PacketKind.MOVE : wrapper.hasRotationChanged() ? PacketKind.ROTATION : PacketKind.FLYING;
            frame = PacketFrame.movement(sequence, now, kind, new MovementData(
                    new Vec3(location.getX(), location.getY(), location.getZ()), location.getYaw(), location.getPitch(),
                    wrapper.hasPositionChanged(), wrapper.hasRotationChanged(), wrapper.isOnGround()));
        } else if (type == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                frame = PacketFrame.action(sequence, now, PacketKind.ATTACK,
                        new ActionData(wrapper.getEntityId(), 0, 0, 0, -1, wrapper.isSneaking().orElse(false), 0));
            }
        } else if (type == PacketType.Play.Client.ATTACK) {
            WrapperPlayClientAttack wrapper = new WrapperPlayClientAttack(event);
            frame = PacketFrame.action(sequence, now, PacketKind.ATTACK,
                    new ActionData(wrapper.getEntityId(), 0, 0, 0, -1, false, 0));
        } else if (type == PacketType.Play.Client.ANIMATION) {
            frame = PacketFrame.action(sequence, now, PacketKind.SWING, ActionData.NONE);
        } else if (type == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            WrapperPlayClientPlayerBlockPlacement wrapper = new WrapperPlayClientPlayerBlockPlacement(event);
            Vector3i block = wrapper.getBlockPosition();
            frame = PacketFrame.action(sequence, now, PacketKind.BLOCK_PLACE,
                    new ActionData(-1, block.getX(), block.getY(), block.getZ(), wrapper.getFaceId(), false, 0));
        } else if (type == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging wrapper = new WrapperPlayClientPlayerDigging(event);
            Vector3i block = wrapper.getBlockPosition();
            PacketKind kind = wrapper.getAction() == DiggingAction.RELEASE_USE_ITEM ? PacketKind.RELEASE_USE_ITEM : PacketKind.BLOCK_DIG;
            frame = PacketFrame.action(sequence, now, kind,
                    new ActionData(-1, block.getX(), block.getY(), block.getZ(), wrapper.getBlockFaceId(), false,
                            wrapper.getAction().ordinal()));
        } else if (type == PacketType.Play.Client.USE_ITEM) {
            frame = PacketFrame.action(sequence, now, PacketKind.USE_ITEM, ActionData.NONE);
        } else if (type == PacketType.Play.Client.CLICK_WINDOW) {
            frame = PacketFrame.action(sequence, now, PacketKind.INVENTORY_CLICK, ActionData.NONE);
        } else if (type == PacketType.Play.Client.CLOSE_WINDOW) {
            frame = PacketFrame.action(sequence, now, PacketKind.INVENTORY_CLOSE, ActionData.NONE);
        } else if (type == PacketType.Play.Client.ENTITY_ACTION) {
            WrapperPlayClientEntityAction wrapper = new WrapperPlayClientEntityAction(event);
            int code = actionCode(wrapper.getAction());
            frame = PacketFrame.action(sequence, now, PacketKind.ENTITY_ACTION,
                    new ActionData(-1, 0, 0, 0, -1, code == 1, code));
        } else if (type == PacketType.Play.Client.VEHICLE_MOVE) {
            WrapperPlayClientVehicleMove wrapper = new WrapperPlayClientVehicleMove(event);
            Vector3d position = wrapper.getPosition();
            frame = PacketFrame.movement(sequence, now, PacketKind.VEHICLE_MOVE,
                    new MovementData(new Vec3(position.getX(), position.getY(), position.getZ()), wrapper.getYaw(),
                            wrapper.getPitch(), true, true, wrapper.isOnGround()));
        } else if (type == PacketType.Play.Client.PONG) {
            WrapperPlayClientPong wrapper = new WrapperPlayClientPong(event);
            frame = PacketFrame.transaction(sequence, now, PacketKind.TRANSACTION_RESPONSE, wrapper.getId(), true);
        } else if (type == PacketType.Play.Client.WINDOW_CONFIRMATION) {
            WrapperPlayClientWindowConfirmation wrapper = new WrapperPlayClientWindowConfirmation(event);
            frame = PacketFrame.transaction(sequence, now, PacketKind.TRANSACTION_RESPONSE,
                    wrapper.getActionId(), wrapper.isAccepted());
        }
        if (frame != null) {
            if (session.firewall().validate(frame) == PacketFirewall.Decision.DROP) {
                event.setCancelled(true);
                return;
            }
            pipeline.receive(playerId, frame);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        UUID playerId = event.getUser().getUUID();
        PlayerSession session = playerId == null ? null : sessions.get(playerId);
        if (session == null) return;
        long now = System.nanoTime();
        long sequence = sequences.next(playerId);
        PacketTypeCommon type = event.getPacketType();
        PacketFrame frame = null;
        if (type == PacketType.Play.Server.ENTITY_VELOCITY) {
            WrapperPlayServerEntityVelocity wrapper = new WrapperPlayServerEntityVelocity(event);
            if (wrapper.getEntityId() == session.entityId()) frame = PacketFrame.velocity(sequence, now,
                    PacketKind.SERVER_VELOCITY, vector(wrapper.getVelocity()));
        } else if (type == PacketType.Play.Server.EXPLOSION) {
            frame = PacketFrame.velocity(sequence, now, PacketKind.SERVER_EXPLOSION,
                    vector(new WrapperPlayServerExplosion(event).getKnockback()));
        } else if (type == PacketType.Play.Server.PLAYER_POSITION_AND_LOOK) {
            frame = PacketFrame.velocity(sequence, now, PacketKind.SERVER_TELEPORT,
                    vector(new WrapperPlayServerPlayerPositionAndLook(event).getPosition()));
        } else if (type == PacketType.Play.Server.UPDATE_HEALTH) {
            frame = PacketFrame.scalar(sequence, now, PacketKind.SERVER_HEALTH,
                    new WrapperPlayServerUpdateHealth(event).getHealth());
        }
        if (frame != null) pipeline.send(playerId, frame);
    }

    private static int actionCode(WrapperPlayClientEntityAction.Action action) {
        if (action == WrapperPlayClientEntityAction.Action.START_SNEAKING) return 1;
        if (action == WrapperPlayClientEntityAction.Action.STOP_SNEAKING) return 2;
        if (action == WrapperPlayClientEntityAction.Action.START_SPRINTING) return 3;
        if (action == WrapperPlayClientEntityAction.Action.STOP_SPRINTING) return 4;
        return 0;
    }

    private static Vec3 vector(Vector3d vector) {
        return new Vec3(vector.getX(), vector.getY(), vector.getZ());
    }

    private static boolean payloadAllowed(PacketReceiveEvent event, PacketTypeCommon type, PlayerSession session, long now) {
        if (type == PacketType.Play.Client.PLUGIN_MESSAGE) {
            byte[] data = new WrapperPlayClientPluginMessage(event).getData();
            int bytes = data == null ? 0 : data.length;
            return session.firewall().inspectPayload(PayloadType.PLUGIN_MESSAGE, bytes, 0, now)
                    == PacketFirewall.Decision.ALLOW;
        }
        if (type == PacketType.Play.Client.EDIT_BOOK) {
            WrapperPlayClientEditBook book = new WrapperPlayClientEditBook(event);
            int characters = 0;
            for (String page : book.getPages()) {
                if (page != null) characters = saturatingAdd(characters, page.length());
            }
            return session.firewall().inspectPayload(PayloadType.BOOK, 0, characters, now)
                    == PacketFirewall.Decision.ALLOW;
        }
        if (type == PacketType.Play.Client.UPDATE_SIGN) {
            String[] lines = new WrapperPlayClientUpdateSign(event).getTextLines();
            int characters = 0;
            if (lines != null) for (String line : lines) {
                if (line != null) characters = saturatingAdd(characters, line.length());
            }
            return session.firewall().inspectPayload(PayloadType.SIGN, 0, characters, now)
                    == PacketFirewall.Decision.ALLOW;
        }
        if (type == PacketType.Play.Client.TAB_COMPLETE) {
            String text = new WrapperPlayClientTabComplete(event).getText();
            return session.firewall().inspectPayload(PayloadType.COMMAND, 0, text == null ? 0 : text.length(), now)
                    == PacketFirewall.Decision.ALLOW;
        }
        return true;
    }

    private static int saturatingAdd(int current, int addition) {
        if (addition > Integer.MAX_VALUE - current) return Integer.MAX_VALUE;
        return current + addition;
    }
}
