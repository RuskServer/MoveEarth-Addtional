package com.ruskserver.moveearth_addtional.compat.tacz;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import java.io.IOException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Inspect the resolved dependency without initializing Minecraft client classes. */
class TaczOfficialCompatibilityTest {
    private static final String ROOT="com/tacz/guns/";
    private static ClassNode read(String name) throws IOException {
        try(var stream=TaczOfficialCompatibilityTest.class.getClassLoader().getResourceAsStream(name+".class")){
            assertNotNull(stream,"Missing dependency class: "+name);
            var node=new ClassNode();new ClassReader(stream).accept(node,0);return node;
        }
    }
    private static MethodNode method(ClassNode owner,String name,String desc){
        return owner.methods.stream().filter(m->m.name.equals(name)&&m.desc.equals(desc)).findFirst().orElseThrow(
                ()->new AssertionError("Missing method "+owner.name+"."+name+desc));
    }
    private static List<MethodInsnNode> calls(MethodNode method){
        var result=new ArrayList<MethodInsnNode>();for(var insn:method.instructions)if(insn instanceof MethodInsnNode call)result.add(call);return result;
    }
    @Test void craftHookTargetsSingleResultBeforeTheOutputSplitLoop() throws IOException {
        var target=method(read(ROOT+"inventory/GunSmithTableMenu"),"lambda$doCraft$4",
                "(Lnet/minecraft/world/entity/player/Player;Lcom/tacz/guns/crafting/GunSmithTableRecipe;Lnet/neoforged/neoforge/items/IItemHandler;)V");
        var calls=calls(target);
        assertEquals(1,calls.stream().filter(c->c.owner.equals(ROOT+"crafting/GunSmithTableRecipe")&&c.name.equals("getResultItem")).count());
        int result=-1,split=-1;
        for(int i=0;i<calls.size();i++){if(calls.get(i).name.equals("getResultItem"))result=i;if(calls.get(i).name.equals("split"))split=i;}
        assertTrue(result>=0&&split>result,"Reward hook must precede output stack splitting");
    }
    @Test void lensHookMatchesBufferAwareRenderingAndShadowFields() throws IOException {
        var lens=read(ROOT+"client/model/BedrockAttachmentModel");
        method(lens,"renderOcularAndDivision","(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIZLnet/minecraft/client/renderer/MultiBufferSource;)V");
        for(String field:List.of("isScopeOcular","ocularNodePaths","attachmentItem","currentGunItem"))
            assertTrue(lens.fields.stream().anyMatch(f->f.name.equals(field)),"Missing shadow "+field);
        method(read(ROOT+"client/event/CameraSetupEvent"),"applyScopeMagnification","(Lnet/neoforged/neoforge/client/event/ViewportEvent$ComputeFov;)V");
    }
    @Test void legacyArmEntryDelegatesToTheWrappedBufferAwareEntry() throws IOException {
        var helper=read(ROOT+"util/RenderHelper");
        String arguments="Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;I";
        String wrapped="("+arguments+"Lnet/minecraft/client/renderer/MultiBufferSource;)V";
        method(helper,"renderFirstPersonArm",wrapped);
        assertTrue(calls(method(helper,"renderFirstPersonArm","("+arguments+")V")).stream().anyMatch(
                c->c.owner.equals(helper.name)&&c.name.equals("renderFirstPersonArm")&&c.desc.equals(wrapped)));
    }
    @Test void deferredPipelineKeepsMaskAndReticleAroundThePipHook() throws IOException {
        var renderer=read(ROOT+"client/renderer/scope/ScopeLensRenderer");
        var capture=method(renderer,"capture","(FFFILcom/tacz/guns/client/resource/pojo/display/attachment/ScopeLensConfig;Ljava/util/function/Consumer;Ljava/util/function/Consumer;)Z");
        var render=method(renderer,"render","()V");
        assertEquals(1,calls(capture).stream().filter(c->c.owner.endsWith("ModConfigSpec$BooleanValue")&&c.name.equals("get")).count());
        assertEquals(2,calls(render).stream().filter(c->c.owner.endsWith("ModConfigSpec$BooleanValue")&&c.name.equals("get")).count(),"The cosmetic-only draw gate must remain ordinal 1");
        var draw=calls(render).stream().filter(c->c.owner.equals(renderer.name)&&c.name.equals("drawLens")).findFirst().orElseThrow();
        assertEquals("(Lcom/tacz/guns/client/renderer/scope/ScopeLensRenderer$Lens;IILcom/tacz/guns/client/renderer/scope/ScopeLensContour$Lookup;)V",draw.desc);
        var list=calls(render);int pip=list.indexOf(draw);
        assertTrue(list.subList(0,pip).stream().anyMatch(c->c.name.equals("_glFramebufferTexture2D")),"Saved-mask FBO must receive final scene before PIP");
        assertTrue(list.subList(pip+1,list.size()).stream().anyMatch(c->c.owner.equals("com/mojang/blaze3d/vertex/BufferUploader")&&c.name.equals("drawWithShader")),"Native reticles must draw after PIP");
        assertEquals(1,read(ROOT+"client/renderer/scope/ScopeLensRenderer$Lens").methods.stream().filter(m->m.name.equals("<init>")).count());
    }

    @Test void lunarHookStillCoversTheTaczBlockTrace() throws IOException {
        var trace = read(ROOT + "util/block/BlockRayTrace");
        method(trace, "canPassThrough", "(Lnet/minecraft/world/level/block/state/BlockState;)Z");
        var target = method(trace, "rayTraceBlocks",
                "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;");
        assertTrue(read(ROOT + "entity/EntityKineticBullet").methods.stream()
                .flatMap(m -> calls(m).stream()).anyMatch(c -> c.owner.equals(trace.name)
                        && c.name.equals(target.name) && c.desc.equals(target.desc)));
    }

    @Test void sableCompatibilityGateControlsTheBulletBlockRayTrace() throws IOException {
        var sable = read(ROOT + "compat/sable/SableCompat");
        method(sable, "isEnabled", "()Z");
        var rayTrace = method(read(ROOT + "util/block/BlockRayTrace"), "rayTraceBlocks",
                "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;");
        assertTrue(calls(rayTrace).stream().anyMatch(call ->
                call.owner.equals(sable.name) && call.name.equals("isEnabled") && call.desc.equals("()Z")));
    }

    @Test void upstreamInitializesStencilBeforeItemRendering() throws IOException {
        var helper=read(ROOT+"util/RenderHelper");
        var initialize=method(helper,"initializeItemEntityStencil","()V");
        assertTrue(calls(initialize).stream().anyMatch(c->c.name.equals("enableStencil")));
        var render=method(helper,"enableItemEntityStencilTest","()V");
        assertFalse(calls(render).stream().anyMatch(c->c.name.equals("enableStencil")),
                "Removed compatibility patch requires upstream to avoid reallocating during hand rendering");
    }
}
