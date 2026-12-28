package pl.tunel;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TunelConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue MAX_LENGTH =
            B.comment("Najdluzszy tunel w blokach").defineInRange("maxDlugosc", 500, 1, 2000);
    public static final ModConfigSpec.IntValue BLOCKS_PER_TICK =
            B.comment("Ile blokow kopac na tick (mniej = mniejszy lag)").defineInRange("blokiNaTick", 40, 1, 1000);
    public static final ModConfigSpec.IntValue MOUNTAIN_PER_TICK =
            B.comment("Ile blokow gory stawiac na tick").defineInRange("blokiGoryNaTick", 400, 1, 5000);
    public static final ModConfigSpec.BooleanValue ONLY_OPS =
            B.comment("true = komendy tylko dla operatorow").define("tylkoOperatorzy", false);
    public static final ModConfigSpec SPEC = B.build();

    private TunelConfig() {}
}
