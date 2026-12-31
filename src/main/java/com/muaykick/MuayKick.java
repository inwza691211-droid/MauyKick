package com.muaykick;

import net.minecraftforge.fml.common.Mod;

@Mod(MuayKick.ID)
public class MuayKick {
    public static final String ID = "muaykick";

    public MuayKick() {
        Net.init();
    }
}
