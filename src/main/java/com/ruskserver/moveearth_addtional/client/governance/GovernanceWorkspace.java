package com.ruskserver.moveearth_addtional.client.governance;

import com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

/** Client draft graph. Only complete, connected, typed scripts compile to server clauses. */
final class GovernanceWorkspace {
    enum Part { TRIGGER, SUBJECT, VICTIM, TARGET, SCOPE, ACTION }
    record Script(UUID id,int x,int y,Trigger trigger,Subject subject,Victim victim,Target target,Scope scope,Action action,boolean combined,int limit,Filter filter) {
        Script(UUID id,int x,int y,Trigger trigger,Subject subject,Victim victim,Target target,Scope scope,Action action,boolean combined){
            this(id,x,y,trigger,subject,victim,target,scope,action,combined,1,null);
        }
        static Script empty(Trigger trigger,int x,int y) { return new Script(UUID.randomUUID(),x,y,trigger,null,null,null,null,null,false); }
        Enum<?> value(Part p) {return switch(p){case TRIGGER->trigger;case SUBJECT->subject;case VICTIM->victim;case TARGET->target;case SCOPE->scope;case ACTION->action;};}
        Script set(Part p,Enum<?> v) {
            return new Script(id,x,y,p==Part.TRIGGER?(Trigger)v:trigger,p==Part.SUBJECT?(Subject)v:subject,
                    p==Part.VICTIM?(Victim)v:victim,p==Part.TARGET?(Target)v:target,p==Part.SCOPE?(Scope)v:scope,p==Part.ACTION?(Action)v:action,p!=Part.TRIGGER&&combined,limit,p==Part.SUBJECT&&v!=subject||p==Part.TRIGGER&&v==Trigger.DEPLOY?null:filter);
        }
        Script move(int x,int y){return new Script(id,x,y,trigger,subject,victim,target,scope,action,combined,limit,filter);}
        boolean complete(){return trigger!=null&&subject!=null&&target!=null&&scope!=null&&action!=null&&(trigger!=Trigger.ATTACK||victim!=null);}
        GovernanceRule compile(){return new GovernanceRule(trigger,subject,trigger==Trigger.ATTACK?victim:Victim.ANY,target,scope,action,action==Action.LIMIT?limit:0,filter);}
    }
    record Loose(UUID id,Part part,Enum<?> value,int x,int y) { }
    record State(List<Script> scripts,List<Loose> loose) { }
    private final boolean treaty;
    private final List<Script> scripts=new ArrayList<>();
    private final List<Loose> loose=new ArrayList<>();
    private final Deque<State> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    GovernanceWorkspace(boolean treaty,List<GovernanceRule> rules){
        this.treaty=treaty;
        for(var r:rules)scripts.add(new Script(UUID.randomUUID(),16,16+scripts.size()*200,r.trigger(),r.subject(),r.victim(),r.target(),r.scope(),r.action(),false,Math.max(1,r.limit()),r.filter()));
    }
    List<Script> scripts(){return List.copyOf(scripts);}
    List<Loose> loose(){return List.copyOf(loose);}
    Script script(UUID id){return scripts.stream().filter(s->s.id.equals(id)).findFirst().orElse(null);}
    Loose loose(UUID id){return loose.stream().filter(s->s.id.equals(id)).findFirst().orElse(null);}
    boolean compatible(Script s,Part p,Enum<?> value){
        if(value==null||!switch(p){case TRIGGER->value instanceof Trigger;case SUBJECT->value instanceof Subject;case VICTIM->value instanceof Victim;case TARGET->value instanceof Target;case SCOPE->value instanceof Scope;case ACTION->value instanceof Action;})return false;
        if(p==Part.VICTIM&&s.trigger!=Trigger.ATTACK)return false;
        var n=s.set(p,value);
        if(!treaty&&(n.subject!=null&&n.subject!=Subject.HOST||n.victim==Victim.PARTNER||n.victim==Victim.COUNTERPARTY))return false;
        if(n.trigger!=null&&n.target!=null&&!accepts(n.trigger,n.target))return false;
        if(n.trigger!=Trigger.ATTACK&&n.victim!=null&&n.victim!=Victim.ANY)return false;
        return n.action==null||permits(n.trigger,n.target,n.scope,n.action);
    }
    private State snapshot(){return new State(List.copyOf(scripts),List.copyOf(loose));}
    private void restore(State s){scripts.clear();scripts.addAll(s.scripts);loose.clear();loose.addAll(s.loose);}
    private void checkpoint(){undo.addLast(snapshot());while(undo.size()>50)undo.removeFirst();redo.clear();}
    boolean canUndo(){return !undo.isEmpty();} boolean canRedo(){return !redo.isEmpty();}
    void undo(){if(canUndo()){redo.addLast(snapshot());restore(undo.removeLast());}}
    void redo(){if(canRedo()){undo.addLast(snapshot());restore(redo.removeLast());}}
    UUID add(Trigger trigger,int x,int y){
        if(used()>=MAX_RULES)return null;checkpoint();var s=Script.empty(trigger,x,y);scripts.add(s);return s.id;
    }
    boolean set(UUID id,Part part,Enum<?> value){
        var s=script(id);if(s==null||!compatible(s,part,value))return false;
        if(s.value(part)==value)return true;checkpoint();scripts.set(scripts.indexOf(s),s.set(part,value));return true;
    }
    /** A drop is atomic: invalid destinations preserve the original connection. */
    boolean connect(UUID destination,Part part,Enum<?> value,UUID source,boolean fromLoose){
        var target=script(destination);if(target==null||part==Part.TRIGGER||!compatible(target,part,value))return false;
        var original=source==null?null:script(source);var floating=fromLoose?loose(source):null;
        if(source!=null&&(fromLoose?floating==null||floating.part!=part||floating.value!=value:original==null||original.value(part)!=value))return false;
        if(!fromLoose&&Objects.equals(source,destination))return true;
        Enum<?> old=target.value(part);
        if(original!=null&&!fromLoose&&old!=null&&!compatible(original,part,old))return false;
        checkpoint();
        // Replacing a filled socket swaps the old part back to the source, so nothing is lost.
        if(original!=null&&!fromLoose){
            scripts.set(scripts.indexOf(original),original.set(part,old));
        }
        if(floating!=null){loose.remove(floating);if(old!=null)loose.add(new Loose(floating.id,part,old,floating.x,floating.y));}
        scripts.set(scripts.indexOf(target),target.set(part,value));return true;
    }
    boolean floatPart(Part part,Enum<?> value,UUID source,boolean fromLoose,int x,int y){
        if(part==Part.TRIGGER||loose.size()>=64&&!fromLoose)return false;
        var s=source==null?null:script(source);var l=fromLoose?loose(source):null;
        if(source!=null&&(fromLoose?l==null||l.part!=part||l.value!=value:s==null||s.value(part)!=value))return false;
        checkpoint();if(s!=null&&!fromLoose)scripts.set(scripts.indexOf(s),s.set(part,null));
        if(l!=null)loose.remove(l);loose.add(new Loose(l==null?UUID.randomUUID():l.id,part,value,x,y));return true;
    }
    void move(UUID id,int x,int y){var s=script(id);if(s==null||s.x==x&&s.y==y)return;checkpoint();scripts.set(scripts.indexOf(s),s.move(x,y));}
    void remove(UUID id,Part part,boolean fromLoose){
        var s=script(id);var l=loose(id);if(fromLoose?l==null:s==null||part!=Part.TRIGGER&&s.value(part)==null)return;
        checkpoint();if(fromLoose)loose.remove(l);else if(part==Part.TRIGGER)scripts.remove(s);else scripts.set(scripts.indexOf(s),s.set(part,null));
    }
    void arrange(){if(scripts.isEmpty()&&loose.isEmpty())return;checkpoint();for(int i=0;i<scripts.size();i++)scripts.set(i,scripts.get(i).move(16,16+i*200));
        for(int i=0;i<loose.size();i++){var l=loose.get(i);loose.set(i,new Loose(l.id,l.part,l.value,350,16+i*32));}}
    boolean treaty(){return treaty;}
    int used(){return scripts.size()+(int)scripts.stream().filter(Script::combined).count();}
    UUID append(Script source){
        if(used()+(source!=null&&source.combined?2:1)>MAX_RULES)return null;
        var next=source==null?Script.empty(null,0,0):new Script(UUID.randomUUID(),0,0,source.trigger,
                source.subject,source.victim,source.target,source.scope,source.action,source.combined,source.limit,source.filter);
        checkpoint();
        scripts.add(next);
        return next.id;
    }

    // A palette edit (including removal of dependent permissions) is one undo step.
    boolean choose(UUID id,Part part,Enum<?> value,boolean both){
        var s=script(id);
        if(s==null)return false;
        var next=s.set(part,value);
        if(part==Part.TRIGGER){
            if(both&&(value!=Trigger.PLACE||!s.combined&&used()>=MAX_RULES))return false;
            var target=next.target;
            if(value==null||value!=Trigger.ATTACK&&(target==Target.PLAYER||target==Target.VEHICLE||target==Target.ALL)
                    ||value==Trigger.ATTACK&&s.trigger!=Trigger.ATTACK&&target==Target.RAIL)target=null;
            if(value==Trigger.ENTER)target=Target.PLAYER;
            else if(value!=null&&target!=null&&!accepts((Trigger)value,target))target=null;
            next=new Script(id,0,0,next.trigger,next.subject,Victim.ANY,target,next.scope,next.action,both,next.limit,next.filter);
        }
        if(next.action!=null&&!permits(next.trigger,next.target,next.scope,next.action)){
            if(part==Part.ACTION)return false;
            next=next.set(Part.ACTION,null);
        }
        if(value!=null&&!compatible(next,part,value))return false;
        if(!s.equals(next)){
            checkpoint();
            scripts.set(scripts.indexOf(s),next);
        }
        return true;
    }
    void restrict(UUID id,Filter filter){
        var s=script(id);
        if(s==null||s.subject==null||s.subject==Subject.BOTH||s.trigger==Trigger.DEPLOY)return;
        checkpoint();
        scripts.set(scripts.indexOf(s),new Script(id,s.x,s.y,s.trigger,s.subject,s.victim,s.target,s.scope,s.action,s.combined,s.limit,filter));
    }
    void adjust(UUID id,int delta){
        var s=script(id);
        if(s==null||s.action!=Action.LIMIT)return;
        int count=Math.clamp(s.limit+delta,1,999);
        if(count==s.limit)return;
        checkpoint();
        scripts.set(scripts.indexOf(s),new Script(id,s.x,s.y,s.trigger,s.subject,s.victim,s.target,s.scope,s.action,s.combined,count,s.filter));
    }
    String problem(){
        if(!loose.isEmpty())return "loose";if(scripts.isEmpty())return "empty";
        for(var s:scripts){if(!s.complete())return "incomplete";try{s.compile();}catch(IllegalArgumentException|NullPointerException e){return "invalid";}}
        return "";
    }
    boolean needsDistrict(){return scripts.stream().anyMatch(s->s.scope==Scope.DISTRICT);}
    List<GovernanceRule> compile(){if(!problem().isEmpty())throw new IllegalStateException(problem());
        var rules=new ArrayList<GovernanceRule>();
        for(var s:scripts){
            rules.add(s.compile());
            if(s.combined)rules.add(s.set(Part.TRIGGER,Trigger.BREAK).compile());
        }
        return List.copyOf(rules);}
}
