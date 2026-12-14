package com.kuronami.molta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SteamWispParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float swayPhase;

    protected SteamWispParticle(ClientLevel level, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        this.friction = 0.96F;
        this.gravity = -0.08F;
        this.lifetime = 28 + this.random.nextInt(17);
        this.quadSize = 0.22F + this.random.nextFloat() * 0.12F;
        this.swayPhase = this.random.nextFloat() * 6.2831855F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float f = Mth.clamp(((float) this.age + partialTick) / (float) this.lifetime, 0.0F, 1.0F);
        return this.quadSize * (0.7F + 1.3F * f);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed) {
            return;
        }
        double sway = Math.sin((double) this.age * 0.25D + (double) this.swayPhase) * 0.0015D;
        this.xd += sway;
        this.zd += Math.cos((double) this.age * 0.25D + (double) this.swayPhase) * 0.0015D;
        this.setSpriteFromAge(this.sprites);
        float f = (float) this.age / (float) this.lifetime;
        this.alpha = 1.0F - f * f;
    }

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SteamWispParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
