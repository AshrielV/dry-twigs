package com.ashrielv.drytwigs.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A water-drip-style particle, but green: hangs a while, falls, splats. Uses the vanilla drip sprites. */
public class GreenDripParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private int phase; // 0 hang, 1 fall, 2 land
    private int phaseTicks;
    private final int hangTime;

    protected GreenDripParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        setSize(0.01F, 0.01F);
        setColor(0.33F, 0.72F, 0.16F);
        this.gravity = 0;
        this.hangTime = 50 + random.nextInt(30);
        this.lifetime = 400;
        this.xd = this.yd = this.zd = 0;
        setSprite(sprites.get(0, 2));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        phaseTicks++;
        switch (phase) {
            case 0 -> {
                if (phaseTicks >= hangTime) {
                    phase = 1;
                    phaseTicks = 0;
                    setSprite(sprites.get(1, 2));
                }
            }
            case 1 -> {
                yd -= 0.024;
                move(xd, yd, zd);
                yd *= 0.98;
                if (onGround) {
                    phase = 2;
                    phaseTicks = 0;
                    yd = 0;
                    setSprite(sprites.get(2, 2));
                }
            }
            default -> {
                if (phaseTicks > 12) remove();
            }
        }
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new GreenDripParticle(level, x, y, z, sprites);
        }
    }
}
