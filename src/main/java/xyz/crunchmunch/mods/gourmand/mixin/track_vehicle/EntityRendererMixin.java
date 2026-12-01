package xyz.crunchmunch.mods.gourmand.mixin.track_vehicle;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;
import xyz.crunchmunch.mods.gourmand.api.GourmandEntityAttachments;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.Vec3;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @WrapOperation(method = "extractRenderState", at = {
        @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;xOld:D", opcode = Opcodes.GETFIELD),
    }, slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z")))
    private double useVehicleAttachmentAsPositionRefXOld(Entity instance, Operation<Double> original, @Local(name = "partialTicks", argsOnly = true) float partialTicks) {
        if (instance.hasAttached(GourmandEntityAttachments.TRACK_VEHICLE) && instance.isPassenger()) {
            var vehicle = instance.getVehicle();

            return vehicle.xOld + gourmand$getPassengerAttachmentPoint(vehicle, instance, partialTicks).x();
        }

        return original.call(instance);
    }

    @WrapOperation(method = "extractRenderState", at = {
        @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;yOld:D", opcode = Opcodes.GETFIELD),
    }, slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z")))
    private double useVehicleAttachmentAsPositionRefYOld(Entity instance, Operation<Double> original, @Local(name = "partialTicks", argsOnly = true) float partialTicks) {
        if (instance.hasAttached(GourmandEntityAttachments.TRACK_VEHICLE) && instance.isPassenger()) {
            var vehicle = instance.getVehicle();

            return vehicle.yOld + gourmand$getPassengerAttachmentPoint(vehicle, instance, partialTicks).y();
        }

        return original.call(instance);
    }

    @WrapOperation(method = "extractRenderState", at = {
        @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;zOld:D", opcode = Opcodes.GETFIELD),
    }, slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z")))
    private double useVehicleAttachmentAsPositionRefZOld(Entity instance, Operation<Double> original, @Local(name = "partialTicks", argsOnly = true) float partialTicks) {
        if (instance.hasAttached(GourmandEntityAttachments.TRACK_VEHICLE) && instance.isPassenger()) {
            var vehicle = instance.getVehicle();

            return vehicle.zOld + gourmand$getPassengerAttachmentPoint(vehicle, instance, partialTicks).z();
        }

        return original.call(instance);
    }

    @WrapOperation(method = "extractRenderState", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getX()D"),
    }, slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z")))
    private double useVehicleAttachmentAsPositionRefX(Entity instance, Operation<Double> original, @Local(name = "partialTicks", argsOnly = true) float partialTicks) {
        if (instance.hasAttached(GourmandEntityAttachments.TRACK_VEHICLE) && instance.isPassenger()) {
            var vehicle = instance.getVehicle();

            return vehicle.getX() + gourmand$getPassengerAttachmentPoint(vehicle, instance, partialTicks).x();
        }

        return original.call(instance);
    }

    @WrapOperation(method = "extractRenderState", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getY()D"),
    }, slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z")))
    private double useVehicleAttachmentAsPositionRefY(Entity instance, Operation<Double> original, @Local(name = "partialTicks", argsOnly = true) float partialTicks) {
        if (instance.hasAttached(GourmandEntityAttachments.TRACK_VEHICLE) && instance.isPassenger()) {
            var vehicle = instance.getVehicle();

            return vehicle.getY() + gourmand$getPassengerAttachmentPoint(vehicle, instance, partialTicks).y();
        }

        return original.call(instance);
    }

    @WrapOperation(method = "extractRenderState", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getZ()D"),
    }, slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z")))
    private double useVehicleAttachmentAsPositionRefZ(Entity instance, Operation<Double> original, @Local(name = "partialTicks", argsOnly = true) float partialTicks) {
        if (instance.hasAttached(GourmandEntityAttachments.TRACK_VEHICLE) && instance.isPassenger()) {
            var vehicle = instance.getVehicle();

            return vehicle.getZ() + gourmand$getPassengerAttachmentPoint(vehicle, instance, partialTicks).z();
        }

        return original.call(instance);
    }
    
    @Unique
    private static Vec3 gourmand$getPassengerAttachmentPoint(Entity vehicle, Entity passenger, float partialTicks) {
        int passengerIndex = vehicle.getPassengers().indexOf(passenger);
        EntityDimensions dimensions = ((EntityAccessor) vehicle).gourmand$getDimensions();
        
        return dimensions.attachments().getClamped(EntityAttachment.PASSENGER, passengerIndex, vehicle.getYRot(partialTicks));
    }
}
