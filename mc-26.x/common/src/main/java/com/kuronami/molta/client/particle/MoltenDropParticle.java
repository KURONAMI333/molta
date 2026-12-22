package com.kuronami.molta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.RandomSource;
import net.minecraft.util.LightCoordsUtil;

public class MoltenDropParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private boolean landed;

    protected MoltenDropParticle(ClientLevel level, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        this.friction = 0.99F;
        this.gravity = 0.08F;
        this.lifetime = 16 + this.random.nextInt(13);
        this.quadSize = 0.10F + this.random.nextFloat() * 0.06F;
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
        if (this.onGround && !this.landed) {
            this.landed = true;
            this.xd = 0.0D;
            this.yd = 0.0D;
            this.zd = 0.0D;
            int shortened = this.age + 6;
            if (shortened < this.lifetime) {
                this.lifetime = shortened;
            }
        }
        if (this.landed) {
            this.setSprite(this.sprites.get(this.lifetime, this.lifetime));
        } else {
            this.setSpriteFromAge(this.sprites);
        }
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
            return new MoltenDropParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
