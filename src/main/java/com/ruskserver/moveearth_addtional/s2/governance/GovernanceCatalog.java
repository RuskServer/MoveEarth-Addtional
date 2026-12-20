package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.List;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Kind;

/** Browsing categories, independent of ratification and enforcement rules. */
public final class GovernanceCatalog {
    private GovernanceCatalog() { }
    public enum Tab {
        DOMESTIC, TREATIES;
        public boolean includes(Kind kind){return forKind(kind)==this;}
        public List<Kind> newKinds(){return this==DOMESTIC?List.of(Kind.LAW,Kind.CONSTITUTION):List.of(Kind.TREATY);}
        public Kind defaultKind(){return this==DOMESTIC?Kind.LAW:Kind.TREATY;}
    }
    public static Tab forKind(Kind kind){
        return switch(kind){
            case LAW, CONSTITUTION, GOVERNMENT, OFFICE_TIMING->Tab.DOMESTIC;
            case NON_AGGRESSION, RAILWAY, TREATY->Tab.TREATIES;
        };
    }
}
