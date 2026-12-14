package com.kuronami.molta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class MoltenDropParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private boolean landed;

    protected MoltenDropParticle(ClientLevel level, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        this.friction = 0.99F;
        this.gravity = 0.08F;
        this.lifetime = 16 + this.random.nextInt(13);
        this.quadSize = 0.10F + this.random.nextFloat() * 0.06F;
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

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new MoltenDropParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
