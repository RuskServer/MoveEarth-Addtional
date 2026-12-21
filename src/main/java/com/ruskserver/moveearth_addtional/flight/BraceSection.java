package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import java.util.Comparator;
import java.util.List;

/** Shared axial response for all braces crossing one cut. Geometry is constant between hull rebuilds. */
final class BraceSection {
    private final Response[] responses;
    private final double remaining;
    private Vec3 force, moment;

    private record Response(BraceLoad.Crossing crossing, Vec3 linear, Vec3 angular) {}

    BraceSection(List<BraceLoad.Crossing> braces, int contacts) {
        // Canonical order also keeps floating point sums stable across saves and placement orders.
        var ordered = braces.toArray(BraceLoad.Crossing[]::new);
        java.util.Arrays.sort(ordered, Comparator
                .comparing((BraceLoad.Crossing c) -> c.member().brace.a().pos())
                .thenComparing(c -> c.member().brace.b().pos()));
        responses = new Response[ordered.length];
        // For axial direction and lever u=(axis,arm), solve
        // (I + sum(k*u*u^T)) residual = applied. Factor once for all six load components.
        double[][] l = new double[6][6];
        double allowance = 0;
        for (int i=0;i<6;i++) l[i][i]=1;
        for (var c:ordered) {
            double k=c.stiffness()/contacts;
            double[] u=vector(c);
            for (int i=0;i<6;i++) for (int j=0;j<=i;j++) l[i][j]+=k*u[i]*u[j];
            allowance+=c.member().share*(c.member().brace.steel()?.18:.09);
        }
        // A tied section also gains some joint support even with no effective lever.
        // Limit this bonus on broad sections and prevent stacking it into invulnerability.
        remaining=1/(1+Math.min(2.0/3,allowance/Math.sqrt(contacts)));
        for (int i=0;i<6;i++) for (int j=0;j<=i;j++) {
            double value=l[i][j];
            for (int k=0;k<j;k++) value-=l[i][k]*l[j][k];
            l[i][j]=i==j?Math.sqrt(value):value/l[j][j];
        }
        for (int n=0;n<ordered.length;n++) {
            var c=ordered[n];
            double[] v=vector(c);
            for (int i=0;i<6;i++) {
                for (int j=0;j<i;j++) v[i]-=l[i][j]*v[j];
                v[i]/=l[i][i];
            }
            for (int i=5;i>=0;i--) {
                for (int j=i+1;j<6;j++) v[i]-=l[j][i]*v[j];
                v[i]/=l[i][i];
            }
            double k=c.stiffness()/contacts;
            responses[n]=new Response(c,new Vec3(v[0]*k,v[1]*k,v[2]*k),new Vec3(v[3]*k,v[4]*k,v[5]*k));
        }
    }

    private static double[] vector(BraceLoad.Crossing c) {
        var a=c.axis();
        var m=c.arm();
        return new double[]{a.x,a.y,a.z,m.x,m.y,m.z};
    }

    void solve(Vec3 input, Vec3 torque) {
        double fx=input.x, fy=input.y, fz=input.z, mx=torque.x, my=torque.y, mz=torque.z;
        for (var r:responses) {
            var c=r.crossing();
            // All members see the same input. Excess beyond each capacity stays on the hull.
            double share=c.limit(r.linear().dot(input)+r.angular().dot(torque));
            fx-=share*c.axis().x; fy-=share*c.axis().y; fz-=share*c.axis().z;
            mx-=share*c.arm().x; my-=share*c.arm().y; mz-=share*c.arm().z;
        }
        force=new Vec3(fx,fy,fz);
        moment=new Vec3(mx,my,mz);
    }

    Vec3 force(){return force;}
    Vec3 moment(){return moment;}
    double remaining(){return remaining;}
}
