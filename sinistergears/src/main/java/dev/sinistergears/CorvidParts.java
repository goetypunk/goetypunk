package dev.sinistergears;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Generated together with the UV atlas by tools/corvid.py. */
final class CorvidParts {
    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3f, -3f, -4f, 6f, 6f, 8f, false)
                .texOffs(77, 0).addBox(-2.5f, -3.65f, -4.6f, 5f, 4f, 4f, false)
                .texOffs(73, 15).addBox(-2.5f, -1.4f, -5.05f, 5f, 4f, 1f, false)
                .texOffs(11, 24).addBox(-1.5f, -3.55f, 0.65f, 3f, 1f, 3f, false)
                .texOffs(45, 15).addBox(-2.5f, -2.35f, 3.55f, 5f, 4f, 2f, false),
                PartPose.offset(0f, 17f, 0f));
        body.addOrReplaceChild("ruby", CubeListBuilder.create()
                .texOffs(80, 24).addBox(-0.5f, -0.5f, -5.18f, 1f, 2f, 1f, false),
                PartPose.offset(0f, 0f, 0f));
        body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-1f, 0f, 0f, 2f, 1f, 8f, false)
                .texOffs(28, 15).addBox(1f, -0.1f, 0f, 2f, 1f, 6f, false)
                .texOffs(28, 15).addBox(-3f, -0.1f, 0f, 2f, 1f, 6f, true),
                PartPose.offsetAndRotation(0f, -0.6f, 4f, -0.20944f, 0f, 0f));
        body.addOrReplaceChild("key", CubeListBuilder.create()
                .texOffs(23, 15).addBox(-0.5f, -5.2f, -0.52f, 1f, 6f, 1f, false)
                .texOffs(82, 30).addBox(-2.5f, -5.8f, -0.5f, 5f, 1f, 1f, false)
                .texOffs(82, 30).addBox(-2.5f, -3.2f, -0.5f, 5f, 1f, 1f, false)
                .texOffs(35, 24).addBox(2.49f, -5.4f, -0.53f, 1f, 3f, 1f, false)
                .texOffs(35, 24).addBox(-3.49f, -5.4f, -0.53f, 1f, 3f, 1f, true),
                PartPose.offset(0f, -3.6f, 2.1f));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(29, 0).addBox(-3.5f, -5f, -4f, 7f, 6f, 6f, false)
                .texOffs(86, 15).addBox(-1f, -5.55f, -0.5f, 2f, 1f, 4f, false)
                .texOffs(99, 15).addBox(-1.5f, -1.95f, -6.8f, 3f, 2f, 3f, false)
                .texOffs(85, 24).addBox(-1f, -1.95f, -7.8f, 2f, 2f, 1f, false)
                .texOffs(24, 24).addBox(-1f, -0.2f, -6.65f, 2f, 1f, 3f, false)
                .texOffs(95, 30).addBox(-0.5f, -0.1f, -7.7f, 1f, 1f, 1f, false)
                .texOffs(112, 15).addBox(1.4f, -5.4f, -1f, 2f, 1f, 4f, false)
                .texOffs(96, 0).addBox(2.9f, -4.4f, -3.9f, 1f, 4f, 4f, false)
                .texOffs(112, 15).addBox(-3.4f, -5.4f, -1f, 2f, 1f, 4f, true)
                .texOffs(96, 0).addBox(-3.9f, -4.4f, -3.9f, 1f, 4f, 4f, true),
                PartPose.offset(0f, -3f, -3.4f));
        head.addOrReplaceChild("eyes", CubeListBuilder.create()
                .texOffs(40, 24).addBox(3.1f, -3.4f, -2.9f, 1f, 2f, 2f, false)
                .texOffs(100, 30).addBox(1.5f, -3.15f, -4.18f, 2f, 1f, 1f, false)
                .texOffs(40, 24).addBox(-4.1f, -3.4f, -2.9f, 1f, 2f, 2f, true)
                .texOffs(100, 30).addBox(-3.5f, -3.15f, -4.18f, 2f, 1f, 1f, true),
                PartPose.offset(0f, 0f, 0f));
        head.addOrReplaceChild("leftBrow", CubeListBuilder.create()
                .texOffs(92, 24).addBox(0f, -0.95f, -0.46f, 3f, 1f, 2f, false),
                PartPose.offsetAndRotation(1.2f, -3.25f, -4.05f, 0f, 0f, -0.296706f));
        body.addOrReplaceChild("leftLeg", CubeListBuilder.create()
                .texOffs(47, 24).addBox(-1f, 0f, -1f, 2f, 2f, 2f, false)
                .texOffs(103, 24).addBox(-0.5f, 1.8f, -0.5f, 1f, 2f, 1f, false)
                .texOffs(56, 24).addBox(-1f, 3.6f, -1.95f, 2f, 1f, 3f, false)
                .texOffs(107, 30).addBox(-0.92f, 4.03f, -2.4f, 1f, 1f, 1f, false),
                PartPose.offset(1.5f, 2.4f, 0.35f));
        PartDefinition leftWing = body.addOrReplaceChild("leftWing", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-0.1f, -1f, -1.5f, 5f, 2f, 6f, false)
                .texOffs(60, 15).addBox(0.35f, -1.5f, -1.85f, 3f, 3f, 3f, false)
                .texOffs(108, 24).addBox(3.2f, -1.25f, -1.68f, 3f, 1f, 2f, false)
                .texOffs(67, 24).addBox(1.7f, -0.75f, 3.8f, 3f, 1f, 3f, false),
                PartPose.offsetAndRotation(2.85f, -1.5f, -0.9f, 0.139626f, -0.10472f, -0.418879f));
        PartDefinition leftFan = leftWing.addOrReplaceChild("leftFan", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-0.1f, -1.12f, -1.18f, 2f, 2f, 3f, false),
                PartPose.offsetAndRotation(5f, 0f, -0.7f, 0f, -0.139626f, 0.20944f));
        leftFan.addOrReplaceChild("leftFeather0", CubeListBuilder.create()
                .texOffs(0, 30).addBox(-0.15f, -0.58f, -0.95f, 10f, 1f, 2f, false),
                PartPose.offset(0f, 0f, 0f));
        leftFan.addOrReplaceChild("leftFeather1", CubeListBuilder.create()
                .texOffs(25, 30).addBox(-0.15f, -0.58f, -0.95f, 9f, 1f, 2f, false),
                PartPose.offsetAndRotation(0f, 0.17f, 1.68f, 0f, -0.0698132f, 0f));
        leftFan.addOrReplaceChild("leftFeather2", CubeListBuilder.create()
                .texOffs(48, 30).addBox(-0.15f, -0.58f, -0.95f, 7f, 1f, 2f, false),
                PartPose.offsetAndRotation(0f, 0.34f, 3.36f, 0f, -0.139626f, 0f));
        leftFan.addOrReplaceChild("leftFeather3", CubeListBuilder.create()
                .texOffs(67, 30).addBox(-0.15f, -0.58f, -0.95f, 5f, 1f, 2f, false),
                PartPose.offsetAndRotation(0f, 0.51f, 5.04f, 0f, -0.20944f, 0f));
        head.addOrReplaceChild("rightBrow", CubeListBuilder.create()
                .texOffs(92, 24).addBox(-3f, -0.95f, -0.46f, 3f, 1f, 2f, true),
                PartPose.offsetAndRotation(-1.2f, -3.25f, -4.05f, 0f, 0f, 0.296706f));
        body.addOrReplaceChild("rightLeg", CubeListBuilder.create()
                .texOffs(47, 24).addBox(-1f, 0f, -1f, 2f, 2f, 2f, true)
                .texOffs(103, 24).addBox(-0.5f, 1.8f, -0.5f, 1f, 2f, 1f, true)
                .texOffs(56, 24).addBox(-1f, 3.6f, -1.95f, 2f, 1f, 3f, true)
                .texOffs(107, 30).addBox(-0.08f, 4.03f, -2.4f, 1f, 1f, 1f, true),
                PartPose.offset(-1.5f, 2.4f, 0.35f));
        PartDefinition rightWing = body.addOrReplaceChild("rightWing", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-4.9f, -1f, -1.5f, 5f, 2f, 6f, true)
                .texOffs(60, 15).addBox(-3.35f, -1.5f, -1.85f, 3f, 3f, 3f, true)
                .texOffs(108, 24).addBox(-6.2f, -1.25f, -1.68f, 3f, 1f, 2f, true)
                .texOffs(67, 24).addBox(-4.7f, -0.75f, 3.8f, 3f, 1f, 3f, true),
                PartPose.offsetAndRotation(-2.85f, -1.5f, -0.9f, 0.139626f, 0.10472f, 0.418879f));
        PartDefinition rightFan = rightWing.addOrReplaceChild("rightFan", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-1.9f, -1.12f, -1.18f, 2f, 2f, 3f, true),
                PartPose.offsetAndRotation(-5f, 0f, -0.7f, 0f, 0.139626f, -0.20944f));
        rightFan.addOrReplaceChild("rightFeather0", CubeListBuilder.create()
                .texOffs(0, 30).addBox(-9.85f, -0.58f, -0.95f, 10f, 1f, 2f, true),
                PartPose.offset(0f, 0f, 0f));
        rightFan.addOrReplaceChild("rightFeather1", CubeListBuilder.create()
                .texOffs(25, 30).addBox(-8.85f, -0.58f, -0.95f, 9f, 1f, 2f, true),
                PartPose.offsetAndRotation(0f, 0.17f, 1.68f, 0f, 0.0698132f, 0f));
        rightFan.addOrReplaceChild("rightFeather2", CubeListBuilder.create()
                .texOffs(48, 30).addBox(-6.85f, -0.58f, -0.95f, 7f, 1f, 2f, true),
                PartPose.offsetAndRotation(0f, 0.34f, 3.36f, 0f, 0.139626f, 0f));
        rightFan.addOrReplaceChild("rightFeather3", CubeListBuilder.create()
                .texOffs(67, 30).addBox(-4.85f, -0.58f, -0.95f, 5f, 1f, 2f, true),
                PartPose.offsetAndRotation(0f, 0.51f, 5.04f, 0f, 0.20944f, 0f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
