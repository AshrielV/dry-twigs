package com.ashrielv.drytwigs.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A fleck of white ash that floats slowly along the direction it was given, swaying a little, and fades out. */
public class CrackleAshParticle extends TextureSheetParticle {
    /** Share of its own drift the fleck regains each tick, so a push from outside (such as wind) wears off again. */
    private static final double STEADYING = 0.04;
    private static final double SWAY = 0.006;
    private static final int FADE_TICKS = 20;

    private final double driftX;
    private final double driftY;
    private final double driftZ;
    private final float swayPhase;

    protected CrackleAshParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = this.driftX = dx;
        this.yd = this.driftY = dy;
        this.zd = this.driftZ = dz;
        this.friction = (float) (1 - STEADYING);
        this.gravity = 0;
        this.swayPhase = random.nextFloat() * (float) (Math.PI * 2);
        this.lifetime = 60 + random.nextInt(40);
        this.quadSize *= 0.75F;
        setSize(0.02F, 0.02F);
        float shade = 0.82F + random.nextFloat() * 0.16F;
        setColor(shade, shade, shade * 0.97F);
        pickSprite(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        double sway = age * 0.12 + swayPhase;
        xd += (driftX + Math.sin(sway) * SWAY) * STEADYING;
        yd += driftY * STEADYING;
        zd += (driftZ + Math.cos(sway * 0.8) * SWAY) * STEADYING;
        super.tick();
        alpha = Math.clamp((lifetime - age) / (float) FADE_TICKS, 0F, 1F);
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new CrackleAshParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
