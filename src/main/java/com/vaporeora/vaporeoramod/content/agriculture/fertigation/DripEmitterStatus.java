package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import java.util.Locale;

public enum DripEmitterStatus
{
    NO_PIPE,
    NO_SOURCE,
    MULTIPLE_FERTILIZER_TYPES,
    NO_TARGET,
    ALL_FULL,
    NO_USABLE_SOURCE,
    WORKING;

    public String translationKey()
    {
        return "message.vaporeora.drip_emitter." + name().toLowerCase(Locale.ROOT);
    }
}
