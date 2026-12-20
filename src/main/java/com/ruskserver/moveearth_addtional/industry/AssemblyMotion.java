package com.ruskserver.moveearth_addtional.industry;

/** Both directions traverse the same field, disassembly and reconstruction phases. */
public record AssemblyMotion(float field, float dissolve, float build, float fade) {
    public static final int TICKS=52;

    public static AssemblyMotion sample(float elapsed,boolean reverse){
        float t=reverse?TICKS-elapsed:elapsed;
        return new AssemblyMotion(ramp(t,0,15),ramp(t,15,26),ramp(t,26,44),ramp(t,44,TICKS));
    }

    private static float ramp(float t,int start,int end){
        return Math.clamp((t-start)/(end-start),0f,1f);
    }
}
