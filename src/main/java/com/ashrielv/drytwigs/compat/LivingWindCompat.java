package com.ashrielv.drytwigs.compat;

import com.ashrielv.drytwigs.DryTwigs;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Optional, reflection-only bridge to Living Wind (mod id {@code livingwind}).
 *
 * <p>Living Wind blows particles around, which would put a pure particle effect out of step with the
 * fire it is supposed to start. Embers are therefore server-side entities: their path is decided in one
 * place and every player sees the same landing spot. When the server edition of Living Wind is present,
 * the same wind it applies to particles is applied to the embers via {@code WindApi.getAt}.
 *
 * <p>The client-only edition ({@code livingwind_client}) simulates wind separately for each player, so it
 * cannot be used to steer something authoritative; with it, embers simply fly un-blown.
 */
public final class LivingWindCompat {
    private static final String MODID = "livingwind";
    private static boolean initialised;
    private static Method getAt;
    private static Method windX;
    private static Method windZ;

    private LivingWindCompat() {}

    /** The wind vector (blocks-per-tick-ish units, as Living Wind reports it) at a position, or zero. */
    public static Vec3 windAt(ServerLevel level, BlockPos pos) {
        if (!init()) return Vec3.ZERO;
        try {
            Object snapshot = getAt.invoke(null, level, pos);
            if (snapshot == null) return Vec3.ZERO;
            if (windX == null) {
                windX = snapshot.getClass().getMethod("windX");
                windZ = snapshot.getClass().getMethod("windZ");
            }
            double x = ((Number) windX.invoke(snapshot)).doubleValue();
            double z = ((Number) windZ.invoke(snapshot)).doubleValue();
            if (!Double.isFinite(x) || !Double.isFinite(z)) return Vec3.ZERO;
            return new Vec3(x, 0, z);
        } catch (Throwable t) {
            DryTwigs.LOGGER.warn("Living Wind API call failed; embers will ignore wind from now on", t);
            getAt = null;
            return Vec3.ZERO;
        }
    }

    private static boolean init() {
        if (!initialised) {
            initialised = true;
            if (ModList.get().isLoaded(MODID)) {
                try {
                    Class<?> api = Class.forName("com.macatmovie.livingwind.api.WindApi");
                    getAt = api.getMethod("getAt", ServerLevel.class, BlockPos.class);
                    DryTwigs.LOGGER.info("Living Wind detected: brush pile embers will be carried by the wind");
                } catch (Throwable t) {
                    DryTwigs.LOGGER.warn("Living Wind is installed but its WindApi could not be found; embers will ignore wind", t);
                }
            }
        }
        return getAt != null;
    }
}
