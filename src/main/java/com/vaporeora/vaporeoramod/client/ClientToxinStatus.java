package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.network.ToxinStatusPacket;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;

/**
 * Latest toxin snapshot received from the server, used by the pathology screen.
 */
public final class ClientToxinStatus
{
    private static ToxinStatusPacket snapshot = ToxinStatusPacket.empty();

    private ClientToxinStatus()
    {
    }

    public static void update(ToxinStatusPacket packet)
    {
        snapshot = packet;
    }

    public static int acute(RoastingHazard hazard)
    {
        return get(snapshot.acute(), hazard);
    }

    public static int chronic(RoastingHazard hazard)
    {
        return get(snapshot.chronic(), hazard);
    }

    public static int stage(RoastingHazard hazard)
    {
        return get(snapshot.stage(), hazard);
    }

    public static boolean active(RoastingHazard hazard)
    {
        return flag(snapshot.active(), hazard);
    }

    public static boolean courseReady(RoastingHazard hazard)
    {
        return flag(snapshot.courseReady(), hazard);
    }

    public static boolean coursePaused(RoastingHazard hazard)
    {
        return flag(snapshot.coursePaused(), hazard);
    }

    private static int get(int[] values, RoastingHazard hazard)
    {
        final int i = hazard.ordinal();
        return i >= 0 && i < values.length ? values[i] : 0;
    }

    private static boolean flag(boolean[] values, RoastingHazard hazard)
    {
        final int i = hazard.ordinal();
        return i >= 0 && i < values.length && values[i];
    }
}
