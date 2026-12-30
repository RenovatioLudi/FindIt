package gtnhqol.findit.client;

import gtnhqol.findit.FindIt;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.RandomSource;
//#if 26.1.2
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
//#elif 26.2
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
//#elif 26.3
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
//#elif 26.4
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
//#elif 1.21.1
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
//#endif

/**
 * Pink dust particle for {@code UseParticleHighlighter}, matching GTNH FindIt's {@code ParticlePosition}:
 * colour (1, 165/255, 1), dust size, motion x0.1, lifetime x10, no-clip, dies when a newer highlight runs,
 * and drawn with the depth test off so it shows through blocks.
 */
//#if >=26.1.2
final class FindItParticle extends SingleQuadParticle {
//#else
final class FindItParticle extends TextureSheetParticle {
//#endif

    private final SpriteSet sprites;
    private final int version;

    //#if >=26.1.2
    private static SingleQuadParticle.Layer noDepthLayer;
    //#endif

    //#if 26.1.2
    private static SingleQuadParticle.Layer noDepthLayer() {
        if (noDepthLayer == null) {
            RenderPipeline base = RenderPipelines.TRANSLUCENT_PARTICLE;
            RenderPipeline.Builder b = RenderPipeline.builder()
                    .withLocation(FindIt.id("pipeline/particle_no_depth"))
                    .withVertexShader(base.getVertexShader())
                    .withFragmentShader(base.getFragmentShader())
                    .withPolygonMode(base.getPolygonMode())
                    .withCull(base.isCull())
                    .withColorTargetState(base.getColorTargetState())
                    .withVertexFormat(base.getVertexFormat(), base.getVertexFormatMode())
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false));
            for (String s : base.getSamplers()) b.withSampler(s);
            for (var u : base.getUniforms()) {
                if (u.textureFormat() != null) b.withUniform(u.name(), u.type(), u.textureFormat());
                else b.withUniform(u.name(), u.type());
            }
            noDepthLayer = new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, b.build());
        }
        return noDepthLayer;
    }
    //#elif 26.2
    private static SingleQuadParticle.Layer noDepthLayer() {
        if (noDepthLayer == null) {
            RenderPipeline base = RenderPipelines.TRANSLUCENT_PARTICLE;
            RenderPipeline.Builder b = RenderPipeline.builder()
                    .withLocation(FindIt.id("pipeline/particle_no_depth"))
                    .withVertexShader(base.getVertexShader())
                    .withFragmentShader(base.getFragmentShader())
                    .withPolygonMode(base.getPolygonMode())
                    .withCull(base.isCull())
                    .withPrimitiveTopology(base.getPrimitiveTopology())
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false));
            for (BindGroupLayout layout : base.getBindGroupLayouts()) b.withBindGroupLayout(layout);
            ColorTargetState[] targets = base.getColorTargetStates();
            for (int i = 0; i < targets.length; i++) {
                if (targets[i] != null) b.withColorTargetState(i, targets[i]);
            }
            VertexFormat[] bindings = base.getVertexFormatBindings();
            for (int i = 0; i < bindings.length; i++) {
                if (bindings[i] != null) b.withVertexBinding(i, bindings[i]);
            }
            noDepthLayer = new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, b.build());
        }
        return noDepthLayer;
    }
    //#elif 26.3
    private static SingleQuadParticle.Layer noDepthLayer() {
        if (noDepthLayer == null) {
            RenderPipeline base = RenderPipelines.TRANSLUCENT_PARTICLE;
            RenderPipeline.Builder b = RenderPipeline.builder()
                    .withLocation(FindIt.id("pipeline/particle_no_depth"))
                    .withVertexShader(base.getShaders().get(ShaderType.VERTEX))
                    .withFragmentShader(base.getShaders().get(ShaderType.FRAGMENT))
                    .withPolygonMode(base.getPolygonMode())
                    .withCull(base.isCull())
                    .withPrimitiveTopology(base.getPrimitiveTopology())
                    .withPushConstantSize(base.pushConstantSize())
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false));
            for (BindGroupLayout layout : base.getBindGroupLayouts()) b.withBindGroupLayout(layout);
            var targets = base.getColorTargetStates();
            for (int i = 0; i < targets.size(); i++) {
                ColorTargetState ct = targets.get(i);
                if (ct != null) b.withColorTargetState(i, ct);
            }
            var bindings = base.getVertexFormatBindings();
            for (int i = 0; i < bindings.size(); i++) {
                VertexFormat vf = bindings.get(i);
                if (vf != null) b.withVertexBinding(i, vf);
            }
            noDepthLayer = new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, b.build());
        }
        return noDepthLayer;
    }
    //#elif 26.4
    private static SingleQuadParticle.Layer noDepthLayer() {
        if (noDepthLayer == null) {
            ParticleRenderPipelineVariant variant = new ParticleRenderPipelineVariant(
                    "findit_no_depth",
                    ParticleRenderPipelineVariant.OPAQUE.nonOitColorTargetState(),
                    new DepthStencilState(CompareOp.ALWAYS_PASS, false),
                    false,
                    ParticleRenderPipelineVariant.OPAQUE.cull());
            RenderPipeline pipeline = RenderPipelines.particle(new RenderPipelines.ParticleParameters(variant, null));
            noDepthLayer = new SingleQuadParticle.Layer(false, TextureAtlas.LOCATION_PARTICLES, stage -> pipeline);
        }
        return noDepthLayer;
    }
    //#endif

    FindItParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, int version) {
        //#if >=26.1.2
        super(level, x, y, z, 0.0, 0.0, 0.0, sprites.first());
        //#else
        super(level, x, y, z, 0.0, 0.0, 0.0);
        //#endif
        this.sprites = sprites;
        this.version = version;
        this.friction = 0.96f;
        this.speedUpWhenYMotionIsBlocked = true;
        this.hasPhysics = false;
        // DustParticleBase scales initial velocity by 0.1; GTNH ParticlePosition scales by 0.1 once more.
        this.xd *= 0.01;
        this.yd *= 0.01;
        this.zd *= 0.01;

        float shade = this.random.nextFloat() * 0.4f + 0.6f;
        this.rCol = randomizeColor(1.0f, shade);
        this.gCol = randomizeColor(165.0f / 255.0f, shade);
        this.bCol = randomizeColor(1.0f, shade);

        // vanilla dust size: the original's doubling is overwritten by its renderer every frame
        this.quadSize *= 0.75f;
        int base = (int) (8.0 / (this.random.nextDouble() * 0.8 + 0.2));
        this.lifetime = Math.max(base, 1) * 10;
        this.setSpriteFromAge(sprites);
    }

    private float randomizeColor(float channel, float shade) {
        return (this.random.nextFloat() * 0.2f + 0.8f) * channel * shade;
    }

    @Override
    public float getQuadSize(float partial) {
        return this.quadSize * Math.max(0.0f, Math.min(1.0f, (this.age + partial) / this.lifetime * 32.0f));
    }

    @Override
    public void tick() {
        if (this.version != FindItClient.particleVersion()) {
            this.remove();
            return;
        }
        super.tick();
        this.setSpriteFromAge(this.sprites);
    }

    //#if >=26.1.2
    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return noDepthLayer();
    }
    //#elif 1.21.1
    @Override
    public ParticleRenderType getRenderType() {
        // Rendered in FindItClient.renderWorld so the depth test can be disabled without leaking state into other particles.
        return ParticleRenderType.NO_RENDER;
    }

    static void renderAll(Collection<FindItParticle> list, PoseStack pose, float partial) {
        if (list.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        boolean any = false;
        for (FindItParticle p : list) {
            if (!p.isAlive()) continue;
            p.render(buf, camera, partial);
            any = true;
        }
        MeshData mesh = buf.build();
        if (mesh != null) {
            if (any) BufferUploader.drawWithShader(mesh);
            else mesh.close();
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        mc.gameRenderer.lightTexture().turnOffLightLayer();
    }
    //#else
    @Override
    public ParticleRenderType getRenderType() {
        // Rendered in FindItClient.renderWorld so the depth test can be disabled without leaking state into other particles.
        return ParticleRenderType.NO_RENDER;
    }

    static void renderAll(Collection<FindItParticle> list, PoseStack pose, float partial) {
        if (list.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.mulPoseMatrix(pose.last().pose());
        RenderSystem.applyModelViewMatrix();
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        boolean any = false;
        for (FindItParticle p : list) {
            if (!p.isAlive()) continue;
            p.render(buf, camera, partial);
            any = true;
        }
        if (any) tesselator.end();
        else buf.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        mc.gameRenderer.lightTexture().turnOffLightLayer();
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
    }
    //#endif

    /** The 8 generic dust sprites (generic_7..generic_0) from the particle atlas, matching vanilla's dust particle. */
    static SpriteSet dustSprites(Minecraft mc) {
        //#if >=26.1.2
        TextureAtlas atlas = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        //#else
        if (!(mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas)) {
            return null;
        }
        //#endif
        TextureAtlasSprite[] frames = new TextureAtlasSprite[8];
        for (int i = 0; i < 8; i++) {
            String name = "generic_" + (7 - i);
            //#if >=26.1.2
            frames[i] = atlas.getSprite(Identifier.withDefaultNamespace(name));
            //#elif >=1.21.1
            frames[i] = atlas.getSprite(ResourceLocation.withDefaultNamespace(name));
            //#else
            frames[i] = atlas.getSprite(new ResourceLocation("minecraft", name));
            //#endif
        }
        return new SpriteSet() {
            @Override
            public TextureAtlasSprite get(int age, int lifetime) {
                int idx = Math.max(0, Math.min(frames.length - 1, age * (frames.length - 1) / Math.max(lifetime, 1)));
                return frames[idx];
            }

            @Override
            public TextureAtlasSprite get(RandomSource random) {
                return frames[random.nextInt(frames.length)];
            }

            //#if >=26.1.2
            @Override
            public TextureAtlasSprite first() {
                return frames[0];
            }
            //#endif

            //#if >=26.4
            @Override
            public int size() {
                return frames.length;
            }
            //#endif
        };
    }
}
