package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import static com.ruskserver.moveearth_addtional.industry.MachineModuleBlock.Kind.*;

/** A shaft drives its host and up to two identical neighbours. No recursive forwarding. */
final class MachineDrive {
    static final int LIMIT=600, BUFFER=1600;
    static final int ELECTRIC_FE_PER_STEAM=3;
    static int processingCost(int recipeSteamPerTick,boolean electric){
        return recipeSteamPerTick*(electric?ELECTRIC_FE_PER_STEAM:1);
    }
    private final UtilitySupply[] supplies=new UtilitySupply[3];
    private final BlockPos[] motors=new BlockPos[3];
    private int motorCount;
    private BlockPos sideMotor,sidePlate;
    private long nextContact=Long.MIN_VALUE;
    int interfering,sharedSupports;
    boolean sharedMotor,sharedPlate;
    private int plateUsers;
    int layoutFlags(){
        return interfering | (sharedSupports<<4) | (sharedMotor?256:0) | (cooled && plateUsers>1?512:0);
    }
    boolean paused, electric, accelerated, cooled, recovery;
    int stabilizers, batchRisk, failureTicks, drives, boost, carry, heatCarry;
    int heat, energy, cooling;
    RadiatorClimate.Reading survey=new RadiatorClimate.Reading(20,0,0,0);
    private long nextSurvey=Long.MIN_VALUE;
    private int riskUnits;
    private int fuelCarry;
    private boolean allowsMotor;
    private BlockPos recoveryBase, radiatorBase;

    private BlockPos socketOrigin;
    private Direction socketFront;
    private SteamComplex socketType;
    private BlockPos[][] sockets;

    static BlockPos[] surface(BlockPos root,Direction front,Direction face,int n){
        var cells=new BlockPos[n*n];
        for(int a=0;a<n;a++)for(int b=0;b<n;b++){
            int x=face==front.getClockWise()?0:face==front.getCounterClockWise()?n-1:b;
            int y=face==Direction.UP?0:a;
            int z=face==Direction.UP?a:face==front.getOpposite()?n-1:face==front?0:b;
            cells[a*n+b]=ComplexAssembly.offset(root,front,ComplexAssembly.code(x,y,z),1);
        }
        return cells;
    }

    // Cache geometry only. Live module and territory checks still run before spending power.
    private BlockPos socket(ServerLevel w,BlockPos root,Direction front,Direction face,MachineModuleBlock.Kind kind){
        var t=ComplexAssembly.type(w.getBlockState(root));
        if(t==null)return root;
        if(t!=socketType || front!=socketFront || !root.equals(socketOrigin)){
            socketOrigin=root;
            socketFront=front;
            socketType=t;
            sockets=new BlockPos[6][];
        }
        var cells=sockets[face.ordinal()];
        if(cells==null)cells=sockets[face.ordinal()]=surface(root,front,face,t.size);
        for(var q:cells)if(module(w,q,front,face,kind)&&sameOwner(w,root,q))return q;
        return root;
    }

    int flags() {
        return (electric?1:0)|(accelerated?2:0)|(cooled?4:0)|(recovery?8:0)|(stabilizers<<4);
    }
    int heatPercent() { return heat*100/LIMIT; }

    void load(CompoundTag tag) {
        batchRisk=Math.clamp(tag.getInt("BatchRisk"),0,40);
        carry=Math.clamp(tag.getInt("ShaftCarry"),0,3);
        heatCarry=Math.clamp(tag.getInt("ThermalCarry"),-7,7);
        paused=tag.getBoolean("Cooling");
        energy=Math.clamp(tag.getInt("MotorFE"),0,MachineDrive.BUFFER);
        heat=Math.clamp(tag.getInt("DriveHeat"),0,MachineDrive.LIMIT);
        fuelCarry=Math.clamp(tag.getInt("FuelCarry"),0,7);
    }

    void save(CompoundTag tag) {
        tag.putInt("ShaftCarry",carry);
        tag.putInt("ThermalCarry",heatCarry);
        tag.putInt("BatchRisk",batchRisk);
        tag.putBoolean("Cooling",paused);
        tag.putInt("MotorFE", energy);
        tag.putInt("DriveHeat", heat);
        tag.putInt("FuelCarry",fuelCarry);
    }

    // Preserve fractional fuel costs between ticks and across fuel items.
    int boilSteps(int room,int fuel) {
        if(fuel<=0 || room<=0) return 0;
        int max=Math.min(room,Math.max(1,(8*fuel+7-fuelCarry)/(8+speed())));
        return 1+extraSteps(max-1);
    }
    int burn(int steps,int remaining) {
        fuelCarry+=steps*speed();
        int extra=fuelCarry/8;
        fuelCarry%=8;
        // A fraction left in the last tick must not stall the fuel slot.
        return Math.min(remaining,steps+extra);
    }

    int delivered(ServerLevel world,int steps) {
        int result=steps;
        if(risk()>0) for(int i=0;i<steps;i++) if(fails(world.random.nextInt(100))) result--;
        if(result<steps) failureTicks=20;
        return result;
    }



    void inspect(ServerLevel world,BlockPos pos,Direction front) {
        boolean refresh=world.getGameTime()>=nextContact;
        if(refresh)nextContact=world.getGameTime()+10;
        motorCount=interfering=sharedSupports=0;
        allowsMotor=MachineModuleBlock.motorHost(world.getBlockState(pos));
        var rear=socket(world,pos,front,front.getOpposite(),MOTOR);
        if(allowsMotor && module(world,rear,front,front.getOpposite(),MOTOR)) addMotor(rear.relative(front.getOpposite()));
        stabilizers=drives=boost=riskUnits=0;
        scan(world,socket(world,pos,front,front.getClockWise(),DRIVE),front,front.getClockWise());
        scan(world,socket(world,pos,front,front.getCounterClockWise(),DRIVE),front,front.getCounterClockWise());
        if(refresh)sideMotor=allowsMotor?WorkshopSharing.find(world,pos,front,MOTOR):null;
        sharedMotor=allowsMotor && motorCount==0 && WorkshopSharing.stillTouches(world,pos,sideMotor,MOTOR);
        if(sharedMotor)addMotor(sideMotor);
        if(!sharedMotor)for(int i=0;i<motorCount;i++){
            if(WorkshopSharing.consumers(world,motors[i],MOTOR)>1){sharedMotor=true;break;}
        }
        electric=motorCount>0;
        for(int i=motorCount;i<motors.length;i++) {
            supplies[i]=null;
            motors[i]=null;
        }
        accelerated=drives>0;
        recoveryBase=socket(world,pos,front,Direction.UP,RECOVERY);
        recovery=module(world,recoveryBase,front,Direction.UP,RECOVERY);
        var plate=socket(world,pos,front,Direction.UP,RADIATOR);
        boolean radiator=module(world,plate,front,Direction.UP,RADIATOR);
        if(refresh)sidePlate=WorkshopSharing.find(world,pos,front,RADIATOR);
        sharedPlate=!radiator && WorkshopSharing.stillTouches(world,pos,sidePlate,RADIATOR);
        if(sharedPlate){
            plate=sidePlate.below();
            radiator=true;
        }
        if(!plate.equals(radiatorBase) || radiator!=cooled || world.getGameTime()>=nextSurvey) {
            radiatorBase=plate;
            cooled=radiator;
            nextSurvey=world.getGameTime()+20;
            int exposed=openFaces(world,pos);
            if(cooled){
                var p=plate.above();
                var raw=RadiatorClimate.survey(world,p);
                plateUsers=WorkshopSharing.consumers(world,p,RADIATOR);
                survey=new RadiatorClimate.Reading(raw.temperature(),raw.outside(),raw.blocked(),raw.cooling()/plateUsers);
            }
            cooling=2+exposed+(cooled?survey.cooling():0);
        }
    }

    private void scan(ServerLevel world,BlockPos pos,Direction front,Direction side) {
        var host=world.getBlockState(pos).getBlock();
        for(int distance=0;distance<=2;distance++) {
            var next=pos.relative(side);
            if(!world.hasChunkAt(next)) return;
            var state=world.getBlockState(next);
            if(state.is(host) && !ComplexAssembly.formed(state) && !ComplexAssembly.formed(world.getBlockState(pos))
                    && state.getValue(HORIZONTAL_FACING)==front && sameOwner(world,pos,next)) {
                pos=next;
                continue;
            }
            for(int stage=0;stage<2 && module(world,pos,front,side,DRIVE);stage++) {
                pos=next;
                int count=WorkshopSharing.stabilizers(world,pos);
                if(WorkshopSharing.interferes(world,pos,side))interfering++;
                if(count>0)for(var d:Direction.Plane.HORIZONTAL){
                    if(!WorkshopSharing.touches(world,pos,d,STABILIZER))continue;
                    var support=pos.relative(d);
                    for(var other:Direction.Plane.HORIZONTAL){
                        if(other!=d.getOpposite() && WorkshopSharing.touches(world,support,other,DRIVE)){
                            sharedSupports++;
                            break;
                        }
                    }
                }
                contribute(distance,count);
                // A shaft motor powers only the host. Neighbours retain their own supply.
                if(allowsMotor && distance==0 && module(world,pos,front,side,MOTOR)) addMotor(pos.relative(side));
                next=pos.relative(side);
            }
            return;
        }
    }

    void contribute(int distance,int count) {
        int weight=4-distance;
        drives++;
        stabilizers+=count;
        boost+=weight;
        riskUnits+=weight*(10-5*count);
    }

    private static int openFaces(ServerLevel world,BlockPos pos) {
        int n=0;
        for(Direction face:Direction.values()) {
            var p=pos.relative(face);
            if(world.hasChunkAt(p) && world.isEmptyBlock(p)) n++;
        }
        return n;
    }

    static boolean sameOwner(ServerLevel world,BlockPos pos,BlockPos mount) {
        if ((pos.getX()>>4)==(mount.getX()>>4) && (pos.getZ()>>4)==(mount.getZ()>>4)) return true;
        var network=ConduitNetwork.of(world);
        return network.ownerAt(pos).equals(network.ownerAt(mount));
    }

    private static boolean module(ServerLevel world,BlockPos pos,Direction front,Direction side,MachineModuleBlock.Kind kind) {
        var mount=pos.relative(side);
        return world.hasChunkAt(mount) && MachineModuleBlock.attached(world.getBlockState(mount),kind,side,front)
                && sameOwner(world,pos,mount);
    }

    private void addMotor(BlockPos pos) {
        if(!pos.equals(motors[motorCount])) {
            motors[motorCount]=pos;
            supplies[motorCount]=new UtilitySupply();
        }
        motorCount++;
    }

    void charge(ServerLevel world) {
        for(int i=0;i<motorCount && energy<BUFFER;i++){
            var p=motors[i];
            if(!world.hasChunkAt(p) || !(world.getBlockEntity(p) instanceof MachineModuleBlock.Mount mount)
                    || !WorkshopSharing.is(mount.getBlockState(),MOTOR))continue;
            int users=WorkshopSharing.consumers(world,p,MOTOR);
            energy+=mount.drawPower(world,supplies[i],Math.min(BUFFER-energy,BUFFER/users));
        }
    }

    // Quarter steps retain partial speed without banking unused work when starved.
    int speed() { return Math.min(boost,electric?12:8); }
    int extraSteps(int room) {
        carry+=speed();
        int extra=Math.min(room,carry/4);
        carry%=4;
        return extra;
    }
    static int stepCost(int base,int speed) { return base+Math.ceilDiv(base*speed,8); }
    int cost(int base) { return stepCost(base,speed()); }
    int mechanicalRisk() { return Math.ceilDiv(riskUnits,4); }

    static int thermalRisk(int heat) {
        int warm=LIMIT*3/5, hot=LIMIT*4/5;
        if(heat<=warm) return 0;
        if(heat<=hot) return Math.ceilDiv((heat-warm)*5,hot-warm);
        return 5+Math.ceilDiv((heat-hot)*15,LIMIT-hot);
    }
    int risk() { return Math.max(batchRisk,mechanicalRisk())+thermalRisk(heat); }
    boolean fails(int roll) { return roll<risk(); }

    // Heat balance in eighths per tick. Fins touching another panel lose that face.
    static int passive(int air,int fins,boolean cold,boolean high) {
        return 2+air+fins*(3+(cold?1:0)+(high?1:0));
    }
    int generated() { return speed()*2+speed()*speed()/4+interfering*4; }
    int generated(int tier){return Math.round(generated()*ProductionClock.heat(tier)/100f);}
    void balance(boolean boosting) {balance(boosting,0);}
    private void balance(boolean boosting,int tier) {
        heatCarry+=(boosting?generated(tier):0)-cooling;
        heat=Math.clamp(heat+heatCarry/8,0,LIMIT);
        heatCarry%=8;
        if(heat==0 && heatCarry<0 || heat==LIMIT && heatCarry>0) heatCarry=0;
    }

    boolean canRecover() { return recovery && heat>=2; }

    <T extends BlockEntity & DriveHost> void thermalTick(ServerLevel world,T machine,boolean active) {
        if(failureTicks>0) failureTicks--;
        var pos=machine.getBlockPos();
        int before=heat;
        balance(active && accelerated,machine.productionTier());
        // Only the hotter end initiates an exchange. Transfer stored heat, never create it.
        if(heat>=12 && world.getGameTime()%5==0) {
            for(Direction face:Direction.values()) {
                var other=pos.relative(face);
                if(!world.hasChunkAt(other)) continue;
                var adjacent=world.getBlockEntity(other);
                var target=adjacent instanceof DriveHost host ? host.drive() : null;
                if(target!=null && sameOwner(world,pos,other) && conduct(target)) adjacent.setChanged();
            }
        }
        // Turbines already supply exhaust while running. Never pay twice.
        if(recovery && machine.recoveryReady(active)
                && HeatRecovery.capture(world,recoveryBase)) heat=Math.max(0,heat-2);
        if(heat>=LIMIT) paused=true;
        if(heat<=LIMIT*4/5) paused=false;
        if(before!=heat) machine.setChanged();
    }

    boolean conduct(MachineDrive other) {
        int transfer=(heat-other.heat)/12;
        if(transfer<=0) return false;
        heat-=transfer;
        other.heat+=transfer;
        return true;
    }
}
