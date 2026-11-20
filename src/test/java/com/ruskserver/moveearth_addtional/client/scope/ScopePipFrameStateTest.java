package com.ruskserver.moveearth_addtional.client.scope;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ScopePipFrameStateTest {
    @Test void nestedUnselectedOpticsCannotInheritPipButRestoreOuterCapture(){
        var state=new ScopePipFrameState();state.beginFrame();
        long outer=state.beginCapture(true),token=state.captureToken();assertNotEquals(0,token);
        long inner=state.beginCapture(false);assertEquals(0,state.captureToken());
        state.captured(0);assertFalse(state.hasCapture());
        state.endCapture(inner);assertEquals(token,state.captureToken());state.captured(token);
        state.endCapture(outer);assertEquals(0,state.captureToken());assertTrue(state.current(token));
    }
    @Test void oldLensNeverReceivesANewFramesImage(){
        var state=new ScopePipFrameState();state.beginFrame();state.beginCapture(true);
        long token=state.captureToken();state.captured(token);assertTrue(state.current(token));
        state.beginFrame();state.beginCapture(true);state.captured(state.captureToken());
        assertFalse(state.current(token));assertTrue(state.current(state.captureToken()));
    }
    @Test void missingFrameReturnsZoomControlWithoutDisablingLaterCaptures(){
        var state=new ScopePipFrameState();state.beginFrame();assertFalse(state.previousComposite());
        state.composited();state.beginFrame();assertTrue(state.previousComposite());
        state.beginFrame();assertFalse(state.previousComposite());
        state.beginCapture(true);state.captured(state.captureToken());assertTrue(state.current(state.captureToken()));
        state.composited();state.beginFrame();assertTrue(state.previousComposite());
    }
    @Test void resetInvalidatesPendingAndPreviouslySuccessfulImages(){
        var state=new ScopePipFrameState();state.beginFrame();state.beginCapture(true);
        long token=state.captureToken();state.captured(token);state.composited();state.reset();
        assertFalse(state.hasCapture());assertFalse(state.current(token));assertFalse(state.didComposite());
        assertFalse(state.previousComposite());assertEquals(0,state.captureToken());
    }
}
