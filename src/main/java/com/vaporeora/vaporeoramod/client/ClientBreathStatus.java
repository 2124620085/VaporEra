package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.breath.BreathEnvironment;
import com.vaporeora.vaporeoramod.network.BreathStatusPacket;

/**
 * Latest breath snapshot from the server. Shared by the HUD and the
 * pathology page so both always show the same values.
 */
public final class ClientBreathStatus
{
    private static BreathStatusPacket snapshot = BreathStatusPacket.empty();

    private ClientBreathStatus()
    {
    }

    public static void update(BreathStatusPacket packet)
    {
        snapshot = packet;
    }

    public static void reset()
    {
        snapshot = BreathStatusPacket.empty();
    }

    public static boolean diving()
    {
        return snapshot.diving();
    }

    public static int oxygen()
    {
        return snapshot.oxygen();
    }

    public static int maxOxygen()
    {
        return snapshot.maxOxygen();
    }

    public static BreathEnvironment environment()
    {
        return BreathEnvironment.byOrdinal(snapshot.environment());
    }

    public static boolean freshAir()
    {
        return snapshot.freshAir();
    }

    public static int respiratorAir()
    {
        return snapshot.respiratorAir();
    }

    public static int respiratorMax()
    {
        return snapshot.respiratorMax();
    }

    public static boolean hasRespirator()
    {
        return snapshot.respiratorMax() > 0;
    }

    public static float percent()
    {
        return snapshot.maxOxygen() <= 0 ? 0.0F
            : snapshot.oxygen() / (float) snapshot.maxOxygen();
    }
}
