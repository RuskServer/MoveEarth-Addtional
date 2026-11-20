package com.ruskserver.moveearth_addtional.shipyard;

/** Enlarging a facility grows its existing draft without cropping blocks when moving to a smaller one. */
public record ShipyardDesignSize(int width,int height,int depth) {
    public ShipyardDesignSize {
        if(width<1||height<1||depth<1||width>63||height>64||depth>63)
            throw new IllegalArgumentException("Invalid shipyard design size");
    }
    public ShipyardDesignSize expandedTo(int availableWidth,int availableHeight,int availableDepth) {
        var available=new ShipyardDesignSize(availableWidth,availableHeight,availableDepth);
        return new ShipyardDesignSize(Math.max(width,available.width),Math.max(height,available.height),Math.max(depth,available.depth));
    }
}
