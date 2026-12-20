#version 150
uniform float TransitTime;
in vec2 plumeUv;
in vec4 plumeParams;
out vec4 fragColor;
#define sm smoothstep
float hash(vec2 p) {
    vec3 v = fract(p.xyx * .1031);
    v += dot(v, v.yzx + 33.33);
    return fract((v.x+v.y)*v.z);
}
float N(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
float fb(vec2 p) {
    float v=0.,k=.53;
    for(int i=0;i<4;i++){v+=k*N(p);p=mat2(1.75,-1.13,1.13,1.75)*p+14.23;k*=.51;}
    return v;
}
void main(){
 float t=TransitTime-6.2, dt=t-2.25;
 vec2 p=(plumeUv-.5)*3.7;
 float r=length(p);
 if(r>=1.85) discard;
 vec3 col=vec3(0.);
 float alpha=0.;
 vec3 ice=vec3(.32,.65,1.);
 if(plumeParams.r>.5) {
    float pulse=exp(-abs(dt-.055)*10.);
    float wave=exp(-18.*abs(r-max(dt,0.)*1.85))*sm(0.,.12,dt)*(1.-sm(.3,.95,dt));
    col=ice*(pulse*(6.*exp(-r*1.8)+4.*exp(-abs(p.y)*55.))+.8*wave);
 } else {
 float r=length(p);
 vec2 u=p/max(r,.0001);
 float start=sm(-4.90,-3.49,t)*(1.-sm(.66,.78,dt));
 float e=(.65*sm(-4.37,-1.55,t)+.35*sm(-.95,.95,t)-.09*sm(1.,1.88,t)+.09*sm(1.91,2.27,t))*(1.-sm(.32,.755,dt));
 float R=e+.065*start;
 vec2 q=p*3.-u*(t*.63);
 float turb=fb(q+fb(p*5.+t*.3)*1.9);
 float d=r-R*(.81+.4*turb);
 float power=sm(-1.,1.95,t);
 float energy=start*(.72+.35*power+.43*exp(-abs(t+1.55)*5.)+.9*exp(-abs(t-1.75)*6.));
 vec3 blue=vec3(.085,.44,1.0);
  {
 float fog=fb(q*2.+vec2(t*.2,0.)+turb*3.);
 float layer=d+(fog-.5)*.63;
 float cover=1.-sm(.05,.38,layer);
 alpha=start*cover; col=vec3(.025,.03,.066)*fog*fog*alpha;
 float rim=exp(-abs(layer)*8.);
 col+=energy*(blue*rim*pow(fog,3.)*3.+vec3(.13,.045,.27)*exp(-abs(d)*8.)*turb);
 float line=abs(d+.09*(fog-.5));
 col+=energy*blue*(.08+.96*fog)*exp(-line*89.);
 for(int i=0;i<6;i++){
 float id=float(i)+floor(t*4.+float(i)*.33)*17.;
 float angle=N(vec2(id,5.))*6.283;
 vec2 h=vec2(cos(angle),sin(angle));
 float x=dot(p,h);float y=dot(p,vec2(-h.y,h.x));
 float bolt=abs(y+.42*(N(vec2(x*9.,id))-.5)+.065*(N(vec2(x*161.,id))-.5));
 float k=sm(.14,.7,R)*sm(R-.48,R-.14,x)*(1.-sm(R+.02,R+.5,x))*pow(N(vec2(id,33.)),2.);
 col+=energy*k*vec3(.52,.7,1.)*(exp(-bolt*300.)*12.+exp(-bolt*30.));
 }
 float streak=pow(N(floor(u*330.)+.5),9.)*pow(N(u*70.+r*3.+t*6.),3.);
 col+=blue*energy*streak*sm(.45,.95,r)*exp(-2.*abs(d))*1.5;
 }

 float vfx=exp(-abs(dt-.736)*17.)+.26*exp(-abs(t+3.88)*10.);
 float inward=fract((t+2.1)*1.14+.34*power);
   col+=blue*.57*power*(1.-sm(2.08,2.3,t))*exp(-abs(r-R-.84*(1.-inward))*68.)*sin(3.14159*inward);
 float wave=abs(r-max(dt-.735,0.)*4.1);
 col+=ice*exp(-wave*15.)*sm(.74,.77,dt)*(1.-sm(.79,1.34,dt));
 col+=ice*vfx*(7.*exp(-r*4.)+8.*exp(-abs(p.y)*108.-abs(p.x)));
 }
 alpha=max(alpha,min(1.,max(max(col.r,col.b),col.g)));
 if(alpha<.003) discard;
 fragColor=vec4(col/alpha,alpha*(1.-sm(1.45,1.85,r)));
}
