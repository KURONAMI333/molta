package com.kuronami.molta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ForgeSparkParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    protected ForgeSparkParticle(ClientLevel level, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        this.friction = 0.99F;
        this.gravity = 0.06F;
        this.lifetime = 12 + this.random.nextInt(11);
        this.quadSize = 0.06F + this.random.nextFloat() * 0.05F;
        this.setColor(1.0F, 1.0F, 1.0F);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    @Override
    public int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public void tick() {
        double prevYd = this.yd;
        super.tick();
        if (this.removed) {
            return;
        }
        if (this.onGround && prevYd < -0.02D) {
            this.yd = -prevYd * 0.45D;
            this.onGround = false;
        }
        float f = Mth.clamp((float) this.age / (float) this.lifetime, 0.0F, 1.0F);
        if (f < 0.5F) {
            float t = f * 2.0F;
            this.setColor(1.0F, 1.0F - 0.25F * t, 1.0F - 0.75F * t);
        } else {
            float t = (f - 0.5F) * 2.0F;
            this.setColor(1.0F, 0.75F - 0.30F * t, 0.25F - 0.15F * t);
        }
        this.setSpriteFromAge(this.sprites);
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
            return new ForgeSparkParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
