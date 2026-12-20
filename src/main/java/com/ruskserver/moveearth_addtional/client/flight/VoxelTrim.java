package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import java.util.List;

/** Paired studio decorations. Positions are the centers of boxes in the artwork. */
final class VoxelTrim {
    // Atlas rows within each tone, columns are the original accent followed by swatches.
    private enum Finish { PLAIN, TILE, RIM, STRIPE, BADGE, BAND }
    static final int FINISHES=Finish.values().length, ROWS=3*4*FINISHES;
    static int cap(int tile){return tile/FINISHES*FINISHES+Finish.TILE.ordinal();}
    private record Piece(float across,float along,float up,float width,float depth,float height,int tone,Finish finish){}
    private static final Piece[][] REAR={
        { // Foundry
            new Piece(0f,0f,-0.87f,5.5f,4f,0.56f,0,Finish.PLAIN),
            new Piece(0f,0f,-0.34f,5.94f,4.24f,0.5f,2,Finish.RIM),
            new Piece(0f,0f,0.07f,5.2f,3.64f,0.32f,1,Finish.TILE),
            new Piece(-1.63f,0f,1.19f,1.2f,1.95f,1.92f,1,Finish.STRIPE),
            new Piece(-2.08f,0f,0.62f,0.85f,2.78f,0.78f,2,Finish.BADGE),
            new Piece(1.63f,0f,1.19f,1.2f,1.95f,1.92f,1,Finish.STRIPE),
            new Piece(2.08f,0f,0.62f,0.85f,2.78f,0.78f,2,Finish.BADGE)
        },
        { // Crown
            new Piece(0f,0f,-0.87f,5.5f,4f,0.56f,0,Finish.PLAIN),
            new Piece(0f,0f,-0.34f,5.94f,4.24f,0.5f,2,Finish.RIM),
            new Piece(0f,0f,0.07f,5.2f,3.64f,0.32f,1,Finish.TILE),
            new Piece(-1.54f,0f,1.04f,1.52f,1.9f,1.62f,1,Finish.RIM),
            new Piece(-1.98f,0f,2.21f,0.64f,1.9f,0.72f,2,Finish.BADGE),
            new Piece(1.54f,0f,1.04f,1.52f,1.9f,1.62f,1,Finish.RIM),
            new Piece(1.98f,0f,2.21f,0.64f,1.9f,0.72f,2,Finish.BADGE)
        },
        { // Slate
            new Piece(0f,0f,-0.87f,5.5f,4f,0.56f,0,Finish.PLAIN),
            new Piece(0f,0f,-0.34f,5.94f,4.24f,0.5f,2,Finish.RIM),
            new Piece(0f,0f,0.07f,5.2f,3.64f,0.32f,1,Finish.TILE),
            new Piece(-1.7f,0f,1.01f,1.13f,1.8f,1.56f,2,Finish.BAND),
            new Piece(1.7f,0f,1.01f,1.13f,1.8f,1.56f,2,Finish.BAND)
        },
        { // Split
            new Piece(0f,0f,-0.87f,5.5f,4f,0.56f,0,Finish.PLAIN),
            new Piece(0f,0f,-0.34f,5.94f,4.24f,0.5f,2,Finish.RIM),
            new Piece(0f,0f,0.07f,5.2f,3.64f,0.32f,1,Finish.TILE),
            new Piece(-1.54f,0f,0.69f,1.35f,2f,0.92f,1,Finish.RIM),
            new Piece(-1.54f,0f,1.77f,0.6f,1.64f,1.24f,2,Finish.STRIPE),
            new Piece(1.54f,0f,0.69f,1.35f,2f,0.92f,1,Finish.RIM),
            new Piece(1.54f,0f,1.77f,0.6f,1.64f,1.24f,2,Finish.STRIPE)
        },
        { // Pulse
            new Piece(0f,0f,-0.87f,5.5f,4f,0.56f,0,Finish.PLAIN),
            new Piece(0f,0f,-0.34f,5.94f,4.24f,0.5f,2,Finish.RIM),
            new Piece(0f,0f,0.07f,5.2f,3.64f,0.32f,1,Finish.TILE),
            new Piece(-1.53f,0f,1.1f,0.65f,1.65f,1.74f,1,Finish.STRIPE),
            new Piece(-1.68f,0f,2.15f,0.95f,1.65f,0.36f,2,Finish.BAND),
            new Piece(1.53f,0f,1.1f,0.65f,1.65f,1.74f,1,Finish.STRIPE),
            new Piece(1.68f,0f,2.15f,0.95f,1.65f,0.36f,2,Finish.BAND)
        },
        { // Halo
            new Piece(0f,0f,-0.87f,5.5f,4f,0.56f,0,Finish.PLAIN),
            new Piece(0f,0f,-0.34f,5.94f,4.24f,0.5f,2,Finish.RIM),
            new Piece(0f,0f,0.07f,5.2f,3.64f,0.32f,1,Finish.TILE),
            new Piece(-1.93f,0f,0.64f,1.2f,2.64f,0.82f,2,Finish.RIM),
            new Piece(-1.59f,0f,1.51f,0.83f,1.65f,0.92f,1,Finish.BAND),
            new Piece(1.93f,0f,0.64f,1.2f,2.64f,0.82f,2,Finish.RIM),
            new Piece(1.59f,0f,1.51f,0.83f,1.65f,0.92f,1,Finish.BAND)
        },
    };
    private static final Piece[][] FRONT={
        { // Foundry
            new Piece(0f,0f,-0.48f,4.64f,3.28f,0.8f,1,Finish.RIM),
            new Piece(0f,0f,0.1f,4.17f,2.9f,0.36f,2,Finish.PLAIN),
            new Piece(0f,0f,0.74f,2.44f,1.57f,0.92f,1,Finish.RIM),
            new Piece(0f,0f,1.57f,1.28f,1.35f,0.74f,2,Finish.BADGE)
        },
        { // Crown
            new Piece(0f,0f,-0.48f,4.64f,3.28f,0.8f,1,Finish.RIM),
            new Piece(0f,0f,0.1f,4.17f,2.9f,0.36f,2,Finish.PLAIN),
            new Piece(0f,0f,0.65f,2.83f,1.83f,0.74f,1,Finish.RIM),
            new Piece(0f,0f,1.39f,1.85f,1.51f,0.74f,2,Finish.BAND),
            new Piece(0f,0f,1.99f,0.76f,1.1f,0.46f,3,Finish.PLAIN)
        },
        { // Slate
            new Piece(0f,0f,-0.48f,4.64f,3.28f,0.8f,1,Finish.RIM),
            new Piece(0f,0f,0.1f,4.17f,2.9f,0.36f,2,Finish.PLAIN),
            new Piece(0f,0f,0.57f,2.65f,1.58f,0.58f,1,Finish.PLAIN),
            new Piece(0f,0f,1.32f,1.33f,1.42f,0.92f,2,Finish.BAND)
        },
        { // Split
            new Piece(0f,0f,-0.48f,4.64f,3.28f,0.8f,1,Finish.RIM),
            new Piece(0f,0f,0.1f,4.17f,2.9f,0.36f,2,Finish.PLAIN),
            new Piece(0f,0f,0.66f,2.65f,1.72f,0.76f,1,Finish.RIM),
            new Piece(-0.9f,0f,1.46f,0.56f,1.39f,0.84f,2,Finish.STRIPE),
            new Piece(0.9f,0f,1.46f,0.56f,1.39f,0.84f,2,Finish.STRIPE)
        },
        { // Pulse
            new Piece(0f,0f,-0.48f,4.64f,3.28f,0.8f,1,Finish.RIM),
            new Piece(0f,0f,0.1f,4.17f,2.9f,0.36f,2,Finish.PLAIN),
            new Piece(0f,0f,0.52f,2.66f,1.87f,0.48f,1,Finish.RIM),
            new Piece(0f,0f,1.42f,1.34f,1.47f,1.32f,2,Finish.STRIPE)
        },
        { // Halo
            new Piece(0f,0f,-0.48f,4.64f,3.28f,0.8f,1,Finish.RIM),
            new Piece(0f,0f,0.1f,4.17f,2.9f,0.36f,2,Finish.PLAIN),
            new Piece(0f,0f,0.71f,2.66f,1.98f,0.86f,1,Finish.RIM),
            new Piece(0f,0f,1.36f,1.54f,1.44f,0.44f,2,Finish.BAND)
        },
    };

    static void add(List<VoxelModel.Box> boxes,VoxelStyle style,VoxelModel.Box strip){
        var p=style.panels().get(5);
        boolean companion=strip!=null;
        int era=VoxelStyle.tier(5,p.shape())-1;
        int index=era*2+(p.shape()%3==0?0:1);
        float sx=.79f,sy=.79f,sz=.79f*(.76f+p.size()*.12f);
        float x=-4.5f,y=8,z=0;
        if(companion){
            // Use the end of the transformed top surface, keeping the base inside its edge.
            sx*=1+p.length()*.06f;
            sy*=1+p.height()*.06f;
            x=strip.x()+strip.w()-1.64f*sx+style.front().x();
            y=strip.y()+strip.h()+style.front().y();
            z=strip.z()+strip.d()/2+style.front().z();
        }
        for(var piece:(companion?FRONT:REAR)[index]){
            int tile=(era*4+piece.tone)*FINISHES+piece.finish.ordinal();
            boolean accent=switch(piece.finish){case STRIPE,BADGE,BAND->true;default->false;};
            int tint=era==2&&accent&&p.trim()==0?VoxelModel.CYAN:0xffffff;
            boxes.add(new VoxelModel.Box(x+(piece.along-piece.depth/2)*sx,
                    y+(piece.up+(companion?.88f:1.15f)-piece.height/2)*sy,
                    z+(piece.across-piece.width/2)*sz,piece.depth*sx,piece.height*sy,piece.width*sz,
                    tint,5,false,tile,companion));
        }
    }
    static int color(VoxelStyle.Panel panel){
        int original=switch(VoxelStyle.tier(5,panel.shape())){case 1->7;case 2->0;default->9;};
        if(panel.color()==original)return 0xffffff;
        int rgb=VoxelModel.tint(panel.color());
        return 0x808080+((rgb&0xfefefe)>>1);
    }
}
