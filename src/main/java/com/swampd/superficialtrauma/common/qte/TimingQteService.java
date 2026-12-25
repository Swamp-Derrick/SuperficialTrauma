package com.swampd.superficialtrauma.common.qte;

import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative owner of reusable single-player timing QTE sessions. */
public final class TimingQteService {
    private static final Map<UUID, ActiveSession> ACTIVE = new HashMap<>();
    private static int nextSessionId = 1;

    private TimingQteService() {
    }

    public static boolean start(
            ServerPlayer player,
            TimingQteDefinition definition,
            ResultHandler resultHandler
    ) {
        if (hasActive(player)) return false;
        long start = player.serverLevel().getGameTime() + definition.leadInTicks();
        issue(player, definition, generate(player, definition, start), definition.leadInTicks(), null, resultHandler);
        return true;
    }

    /** The client may display one lookahead arc. Only the current session id can score. */
    public static void startSequence(ServerPlayer player, TimingQteDefinition definition,
                                     long deadline, SequenceHandler handler) {
        if (hasActive(player)) return;
        long start = player.serverLevel().getGameTime() + definition.leadInTicks();
        issueSegment(player, definition, generate(player, definition, start), definition.leadInTicks(),
                deadline, handler);
    }

    private static boolean issueSegment(ServerPlayer player, TimingQteDefinition definition,
                                        TimingQteSnapshot current, int leadIn, long deadline, SequenceHandler handler) {
        long now = player.serverLevel().getGameTime();
        long remaining = deadline - now - leadIn;
        // Don't offer a target which the needle can't reach before the operation ends.
        if (remaining < current.successEndTick() || hasActive(player)) return false;
        TimingQteSnapshot candidate = generate(player, definition, 0);
        TimingQteSnapshot next = remaining >= current.perfectStartTick() + candidate.successEndTick()
                ? candidate : null;
        issue(player, definition, current, leadIn, next, (actor, result) -> {
            long newDeadline = handler.handle(actor, result);
            if (next == null || result.failed() || result == TimingQteResult.CANCELLED) return;
            // Ready/submit for this id will arrive after this handler on the same connection.
            if (newDeadline <= 0 || !issueSegment(actor, definition, next, 0, newDeadline, handler)) {
                ModNetworking.sendTimingQteResolved(actor, next.sessionId(), TimingQteResult.CANCELLED);
            }
        });
        return true;
    }

    private static TimingQteSnapshot generate(ServerPlayer player, TimingQteDefinition definition, long cursorStart) {
        float perfectStart = Mth.lerp(
                player.getRandom().nextFloat(),
                definition.earliestPerfectStart(),
                definition.latestPerfectStart()
        );
        float normalStart = perfectStart + definition.perfectArcWidth();
        float successEnd = normalStart + definition.successArcWidth();
        return new TimingQteSnapshot(
                nextSessionId(),
                cursorStart,
                definition.sweepDurationTicks(),
                perfectStart,
                normalStart,
                successEnd
        );
    }

    private static void issue(ServerPlayer player, TimingQteDefinition definition, TimingQteSnapshot snapshot,
                              int leadIn, TimingQteSnapshot next, ResultHandler resultHandler) {
        ACTIVE.put(player.getUUID(), new ActiveSession(
                snapshot,
                new TimingQteServerWindow(snapshot, leadIn, definition.serverResponseGraceTicks(), System.nanoTime()),
                resultHandler
        ));
        ModNetworking.sendTimingQteStarted(player, snapshot, leadIn, next);
    }

    public static boolean hasActive(ServerPlayer player) {
        return ACTIVE.containsKey(player.getUUID());
    }

    public static void ready(ServerPlayer player, int sessionId) {
        ActiveSession active = ACTIVE.get(player.getUUID());
        if (active != null && active.snapshot.sessionId() == sessionId) active.window.ready(System.nanoTime());
    }

    public static void submit(
            ServerPlayer player,
            int sessionId,
            float reportedElapsedTicks,
            boolean pressed
    ) {
        ActiveSession active = ACTIVE.get(player.getUUID());
        if (active == null || active.snapshot.sessionId() != sessionId) {
            return;
        }
        if (!active.window.accepts(reportedElapsedTicks, System.nanoTime())) {
            resolve(player, active, TimingQteResult.MISSED_FAILURE);
            return;
        }
        resolve(player, active, pressed ? active.snapshot.classifyPress(reportedElapsedTicks)
                : TimingQteResult.MISSED_FAILURE);
    }

    public static void tick(ServerPlayer player) {
        ActiveSession active = ACTIVE.get(player.getUUID());
        if (active == null) {
            return;
        }
        if (active.window.expired(System.nanoTime())) {
            resolve(player, active, TimingQteResult.MISSED_FAILURE);
        }
    }

    public static void cancel(ServerPlayer player) {
        ActiveSession active = ACTIVE.remove(player.getUUID());
        if (active != null) {
            ModNetworking.sendTimingQteResolved(
                    player,
                    active.snapshot.sessionId(),
                    TimingQteResult.CANCELLED
            );
        }
    }

    public static void forgetPlayer(UUID playerId) {
        ACTIVE.remove(playerId);
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    private static void resolve(ServerPlayer player, ActiveSession active, TimingQteResult result) {
        if (!ACTIVE.remove(player.getUUID(), active)) {
            return;
        }
        ModNetworking.sendTimingQteResolved(player, active.snapshot.sessionId(), result);
        active.resultHandler.handle(player, result);
    }

    private static int nextSessionId() {
        if (nextSessionId == Integer.MAX_VALUE) {
            nextSessionId = 1;
        }
        return nextSessionId++;
    }

    @FunctionalInterface
    public interface ResultHandler {
        void handle(ServerPlayer player, TimingQteResult result);
    }

    @FunctionalInterface
    public interface SequenceHandler {
        /** Return the current deadline to continue, or zero to stop. */
        long handle(ServerPlayer player, TimingQteResult result);
    }

    private record ActiveSession(
            TimingQteSnapshot snapshot,
            TimingQteServerWindow window,
            ResultHandler resultHandler
    ) {
    }
}
