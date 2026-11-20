package com.ruskserver.moveearth_addtional.client.scope;

/** Render-thread ownership of capture scopes and delayed lens draws. No GPU state is inferred here. */
final class ScopePipFrameState {
    private long frame;
    private long capture;
    private boolean captured;
    private boolean composited;
    private boolean previousComposite;
    void beginFrame(){
        previousComposite=composited;frame++;capture=0;captured=false;composited=false;
    }
    long beginCapture(boolean selected){long previous=capture;capture=selected?frame:0;return previous;}
    void endCapture(long previous){capture=previous;}
    long captureToken(){return capture;}
    void captured(long token){if(token!=0&&token==frame)captured=true;}
    boolean hasCapture(){return captured;}
    boolean current(long token){return captured&&token!=0&&token==frame;}
    void composited(){composited=true;}
    boolean didComposite(){return composited;}
    boolean previousComposite(){return previousComposite;}
    void reset(){capture=0;captured=false;composited=false;previousComposite=false;frame++;}
}
