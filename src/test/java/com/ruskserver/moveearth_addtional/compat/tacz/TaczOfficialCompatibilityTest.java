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
}
