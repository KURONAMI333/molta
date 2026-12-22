package com.kuronami.molta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.RandomSource;

public class SteamJetParticle extends SingleQuadParticle {
    private final SpriteSet sprites;

    protected SteamJetParticle(ClientLevel level, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        this.friction = 0.86F;
        this.gravity = 0.0F;
        this.lifetime = 10 + this.random.nextInt(7);
        this.quadSize = 0.10F + this.random.nextFloat() * 0.08F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed) {
            return;
        }
        this.xd += (this.random.nextFloat() - 0.5F) * 0.012D;
        this.yd += (this.random.nextFloat() - 0.5F) * 0.012D;
        this.zd += (this.random.nextFloat() - 0.5F) * 0.012D;
        this.setSpriteFromAge(this.sprites);
        float f = (float) this.age / (float) this.lifetime;
        this.alpha = 1.0F - f;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
            return new SteamJetParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
