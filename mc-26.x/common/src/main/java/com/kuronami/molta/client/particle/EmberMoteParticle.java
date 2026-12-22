package com.kuronami.molta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.RandomSource;
import net.minecraft.util.LightCoordsUtil;

public class EmberMoteParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private double spiralAngle;

    protected EmberMoteParticle(ClientLevel level, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        this.yd += 0.02D;
        this.friction = 0.98F;
        this.gravity = -0.04F;
        this.lifetime = 28 + this.random.nextInt(19);
        this.quadSize = 0.08F + this.random.nextFloat() * 0.06F;
        this.spiralAngle = this.random.nextDouble() * Math.PI * 2.0D;
        this.setSpriteFromAge(sprites);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed) {
            return;
        }
        this.spiralAngle += 0.35D;
        this.xd += Math.cos(this.spiralAngle) * 0.006D;
        this.zd += Math.sin(this.spiralAngle) * 0.006D;
        this.yd += 0.0008D;
        this.setSpriteFromAge(this.sprites);
        float f = (float) this.age / (float) this.lifetime;
        this.alpha = 1.0F - 0.6F * f;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
            return new EmberMoteParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
