package thehippomaster.MutantCreatures;

import cpw.mods.fml.relauncher.ReflectionHelper;
import industries.angelic.mutantcreatures.mixins.AccessorBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.S0BPacketAnimation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import thehippomaster.MutantCreatures.packet.PacketEHandPos;

public class EnderBlock extends EntityThrowable {
   private static final double grabbedDistance = 1.6;
   private boolean thrownByPlayer;

   public EnderBlock(World world) {
      super(world);
      this.setSize(1.0F, 1.0F);
   }

   public EnderBlock(World world, MutantEnderman enderman, int id) {
      super(world, enderman);
      this.setBlockID(enderman.heldBlock[id]);
      this.setBlockData(enderman.heldBlockData[id]);
      boolean outer = id <= 2;
      boolean right = (id & 1) == 1;
      EntityLivingBase living = enderman.getAttackTarget();
      Vec3 forward = MutantCreatures.getDirVector(this.rotationYaw, outer ? 2.7F : 1.4F);
      Vec3 strafe = MutantCreatures.getDirVector(this.rotationYaw + (right ? 90.0F : -90.0F), outer ? 2.2F : 2.0F);
      this.posX += forward.xCoord + strafe.xCoord;
      this.posY += (double)((outer ? 2.8F : 1.1F) - enderman.getEyeHeight());
      this.posZ += forward.zCoord + strafe.zCoord;
      if (living != null) {
         this.setThrowableHeading(living.posX - this.posX, living.posY - this.posY, living.posZ - this.posZ, 1.4F, 1.0F);
      }

      this.setSize(1.0F, 1.0F);
   }

   public EnderBlock(World world, EntityPlayer player, Block block, int data) {
      super(world, player);
      this.setPosition(this.posX, this.posY, this.posZ);
      this.setBlockID(Block.getIdFromBlock(block));
      this.setBlockData(data);
      this.setGrabbed(true);
      this.setThrowerID(player);
      this.thrownByPlayer = true;
      this.setSize(1.0F, 1.0F);
   }

   protected void entityInit() {
      super.entityInit();
      this.dataWatcher.addObject(16, 0);
      this.dataWatcher.addObject(17, (byte)0);
      this.dataWatcher.addObject(18, (byte)0);
      this.dataWatcher.addObject(19, 0);
   }

   private void setBlockID(int id) {
      this.dataWatcher.updateObject(16, id);
   }

   private void setBlockData(int data) {
      this.dataWatcher.updateObject(17, (byte)data);
   }

   public void setGrabbed(boolean flag) {
      this.dataWatcher.updateObject(18, (byte)(flag ? 1 : 0));
   }

   private void setThrowerID(EntityLivingBase living) {
      this.dataWatcher.updateObject(19, living.getEntityId());
   }

   public int getBlockID() {
      return this.dataWatcher.getWatchableObjectInt(16);
   }

   public int getBlockData() {
      return this.dataWatcher.getWatchableObjectByte(17);
   }

   public boolean getGrabbed() {
      return this.dataWatcher.getWatchableObjectByte(18) == 1;
   }

   public EntityLivingBase getThrowerID() {
      int id = this.dataWatcher.getWatchableObjectInt(19);
      return (EntityLivingBase)this.worldObj.getEntityByID(id);
   }

   protected float getGravityVelocity() {
      if (this.getGrabbed()) {
         return 0.0F;
      } else {
         return this.isThrownByPlayer() ? 0.04F : 0.01F;
      }
   }

   // The thrower itself is gone once they log out.
   private boolean isThrownByPlayer() {
      return this.thrownByPlayer || this.getThrower() instanceof EntityPlayer;
   }

   protected boolean canTriggerWalking() {
      return false;
   }

   public boolean canBeCollidedWith() {
      return this.getGrabbed() && !this.isDead;
   }

   public boolean canBePushed() {
      return this.getGrabbed() && !this.isDead;
   }

   public void onUpdate() {
      super.onUpdate();
      EntityLivingBase thrower = this.getThrower();
      if (this.getGrabbed()) {
         if (thrower == null) {
            thrower = this.getThrowerID();
            if (thrower != null) {
               ReflectionHelper.setPrivateValue(EntityThrowable.class, this, thrower, MutantCreatures.fThrower);
            }
         }

         if (thrower == null) {
            this.setGrabbed(false);
         } else {
            Vec3 vec = thrower.getLookVec();
            double x = thrower.posX + vec.xCoord * 1.6 - this.posX;
            double y = thrower.posY + (double)thrower.getEyeHeight() + vec.yCoord * 1.6 - this.posY;
            double z = thrower.posZ + vec.zCoord * 1.6 - this.posZ;
            float offset = 0.6F;
            this.motionX = x * (double)offset;
            this.motionY = y * (double)offset;
            this.motionZ = z * (double)offset;
            this.moveEntity(this.motionX, this.motionY, this.motionZ);
            if (!this.worldObj.isRemote) {
               EntityPlayer player = (EntityPlayer)thrower;
               ItemStack stack = player.getCurrentEquippedItem();
               boolean gone = player.isDead || player.worldObj != this.worldObj;
               if (gone || stack == null || stack.getItem() != MutantCreatures.endersoulHand) {
                  this.setGrabbed(false);
               }
            } else if (thrower == Minecraft.getMinecraft().thePlayer && this.ticksExisted % 20 == 0) {
               this.sendPositionPacket();
            }
         }
      }

   }

   public Vec3 getLookVec(EntityLiving living) {
      float PI = (float)Math.PI;
      float f1 = MathHelper.cos(-living.rotationYaw * ((float)Math.PI / 180F) - PI);
      float f2 = MathHelper.sin(-living.rotationYaw * ((float)Math.PI / 180F) - PI);
      float f3 = -MathHelper.cos(-living.rotationPitch * ((float)Math.PI / 180F));
      float f4 = MathHelper.sin(-living.rotationPitch * ((float)Math.PI / 180F));
      return Vec3.createVectorHelper((double)(f2 * f3), (double)f4, (double)(f1 * f3));
   }

   public boolean interactFirst(EntityPlayer player) {
      if (!this.worldObj.isRemote && this.getGrabbed() && this.getThrower() == player) {
         if (player.isSneaking()) {
            return super.interactFirst(player);
         }

         this.setGrabbed(false);
         this.moveTowardsHeading(player);
         ItemStack stack = player.getCurrentEquippedItem();
         if (stack != null && stack.getItem() == MutantCreatures.endersoulHand) {
            stack.damageItem(1, player);
         }

         MutantCreatures.sendPacketToAll(player, new S0BPacketAnimation(player, 0));
      }

      return super.interactFirst(player);
   }

   public void moveTowardsHeading(EntityLivingBase living) {
      this.rotationYaw = living.rotationYaw;
      this.rotationPitch = living.rotationPitch;
      float f = 0.4F;
      float PI = (float)Math.PI;
      this.motionX = (double)(-MathHelper.sin(this.rotationYaw / 180.0F * PI) * MathHelper.cos(this.rotationPitch / 180.0F * PI) * f);
      this.motionY = (double)(-MathHelper.sin(this.rotationPitch / 180.0F * PI) * f);
      this.motionZ = (double)(MathHelper.cos(this.rotationYaw / 180.0F * PI) * MathHelper.cos(this.rotationPitch / 180.0F * PI) * f);
      this.setThrowableHeading(this.motionX, this.motionY, this.motionZ, 1.4F, 1.0F);
   }

   protected void onImpact(MovingObjectPosition mop) {
      if (!this.getGrabbed()) {
         EntityLivingBase thrower = this.getThrower();
         boolean hitEntity = mop.typeOfHit == MovingObjectType.ENTITY;
         // An entity or a block without collision (a flower) can hide the wall or floor behind it, which this tick's move would end up in.
         boolean landed = !hitEntity && this.hasCollision(mop) || this.isPathBlocked();
         if (!hitEntity && !landed) {
            return;
         }

         DamageSource source = thrower == null ? DamageSource.causeThrownDamage(this, null) : DamageSource.causeMobDamage(thrower);
         List list = this.worldObj.getEntitiesWithinAABBExcludingEntity(this, this.boundingBox.expand((double)2.0F, (double)2.0F, (double)2.0F));
         list.remove(thrower);

         for(int i = 0; i < list.size(); ++i) {
            Entity entity = (Entity)list.get(i);
            if (!(this.getDistanceSqToEntity(entity) > (double)4.0F)) {
               double x = entity.posX - this.posX;
               double z = entity.posZ - this.posZ;
               double d = Math.sqrt(x * x + z * z);
               entity.motionX = x / d * (double)0.6F;
               entity.motionY = (double)0.2F;
               entity.motionZ = z / d * (double)0.6F;
               entity.attackEntityFrom(source, (float)(6 + this.rand.nextInt(3)));
            }
         }

         if (hitEntity) {
            mop.entityHit.attackEntityFrom(source, 4.0F);
         }

         int[] pos = null;
         if (landed && !this.worldObj.isRemote) {
            pos = this.placeOrDrop();
         }

         if (pos == null) {
            pos = new int[]{MathHelper.floor_double(this.posX), MathHelper.floor_double(this.posY), MathHelper.floor_double(this.posZ)};
         }

         this.worldObj.playAuxSFX(2001, pos[0], pos[1], pos[2], this.getBlockID() + (this.getBlockData() << 12));
         if (landed) {
            this.setDead();
         }

      }
   }

   private boolean hasCollision(MovingObjectPosition mop) {
      Block block = this.worldObj.getBlock(mop.blockX, mop.blockY, mop.blockZ);
      return block.getCollisionBoundingBoxFromPool(this.worldObj, mop.blockX, mop.blockY, mop.blockZ) != null;
   }

   private boolean isPathBlocked() {
      Vec3 start = Vec3.createVectorHelper(this.posX, this.posY, this.posZ);
      Vec3 end = Vec3.createVectorHelper(this.posX + this.motionX, this.posY + this.motionY, this.posZ + this.motionZ);
      // The second flag skips blocks without collision.
      return this.worldObj.func_147447_a(start, end, false, true, false) != null;
   }

   /** Places the block, or drops it if nothing nearby takes it. Returns where it was placed, or null. */
   private int[] placeOrDrop() {
      // Without mobGriefing the mutant enderman throws copies of blocks it left in the world, so those just break.
      if (!this.isThrownByPlayer() && !this.worldObj.getGameRules().getGameRuleBooleanValue("mobGriefing")) {
         return null;
      }

      Block block = Block.getBlockById(this.getBlockID());
      if (block == Blocks.air) {
         return null;
      }

      int data = this.getBlockData();
      for (int[] pos : this.getLandingSpots()) {
         if (block.canPlaceBlockAt(this.worldObj, pos[0], pos[1], pos[2]) && this.worldObj.setBlock(pos[0], pos[1], pos[2], block, data, 3)) {
            return pos;
         }
      }

      ItemStack stack = ((AccessorBlock)block).mutantcreatures$createStackedBlock(data);
      if (stack == null || stack.getItem() == null) {
         // Some blocks, such as doors, have no item of their own.
         Item item = block.getItemDropped(data, this.rand, 0);
         stack = item == null ? null : new ItemStack(item, 1, block.damageDropped(data));
      }

      if (stack != null) {
         this.worldObj.spawnEntityInWorld(new EntityItem(this.worldObj, this.posX, this.posY, this.posZ, stack));
      }

      return null;
   }

   /** The block's own position, the one above, then the rest around it, nearest first. */
   private List<int[]> getLandingSpots() {
      int x = MathHelper.floor_double(this.posX);
      int y = MathHelper.floor_double(this.posY);
      int z = MathHelper.floor_double(this.posZ);
      List<int[]> spots = new ArrayList<int[]>();
      for (int dx = -1; dx <= 1; ++dx) {
         for (int dy = -1; dy <= 1; ++dy) {
            for (int dz = -1; dz <= 1; ++dz) {
               if (dx != 0 || dz != 0 || dy < 0) {
                  spots.add(new int[]{x + dx, y + dy, z + dz});
               }
            }
         }
      }

      spots.sort(Comparator.comparingDouble(pos -> this.getDistanceSq(pos[0] + 0.5, pos[1] + 0.5, pos[2] + 0.5)));
      spots.add(0, new int[]{x, y, z});
      spots.add(1, new int[]{x, y + 1, z});
      return spots;
   }

   public void writeEntityToNBT(NBTTagCompound tagcompound) {
      super.writeEntityToNBT(tagcompound);
      tagcompound.setShort("blockID", (short)this.getBlockID());
      tagcompound.setShort("blockData", (short)this.getBlockData());
   }

   public void readEntityFromNBT(NBTTagCompound tagcompound) {
      super.readEntityFromNBT(tagcompound);
      this.setBlockID(tagcompound.getShort("blockID"));
      this.setBlockData(tagcompound.getShort("blockData"));
      // Vanilla only saves an owner's name for players.
      this.thrownByPlayer = !tagcompound.getString("ownerName").isEmpty();
   }

   private void sendPositionPacket() {
      if (MutantCreatures.isEffectiveClient()) {
         MutantCreatures.wrapper.sendToServer(new PacketEHandPos(this));
      }
   }
}
