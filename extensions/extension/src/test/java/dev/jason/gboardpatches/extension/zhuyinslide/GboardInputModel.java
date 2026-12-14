package dev.jason.gboardpatches.extension.zhuyinslide;

import android.content.Context;
import java.util.*;

public final class GboardInputModel {
    public enum ActionType { PRESS, LONG_PRESS, SLIDE_UP, SLIDE_DOWN, DOWN, UP }
    public enum Intention { DECODE, COMMIT }
    public static final class Wns<E> extends AbstractList<E> {
        private final List<E> values;
        public Wns(Collection<? extends E> values) { this.values = Collections.unmodifiableList(new ArrayList<>(values)); }
        @SuppressWarnings("unchecked") public static <T> Wns<T> n(Collection<? extends T> values) { return values instanceof Wns<?> ? (Wns<T>)values : new Wns<>(values); }
        public E get(int index) { return values.get(index); }
        public int size() { return values.size(); }
    }
    public static final class Entry {
        public int c; public Intention d; public Object e; public int f;
        public Entry(int code, Intention intention, Object payload, int hash) { c=code;d=intention;e=payload;f=hash; }
        @Override public boolean equals(Object value) { if(!(value instanceof Entry))return false;Entry that=(Entry)value;return c==that.c&&d==that.d&&Objects.equals(e,that.e); }
        @Override public int hashCode() { return Objects.hash(c,d,e); }
    }
    public static final class Action {
        public ActionType c; public Wns<Entry> d; public int g; public Wns<String> n; public int[] o;
        public Entry b() { return d.isEmpty()?null:d.get(0); }
        @Override public boolean equals(Object value) { if(!(value instanceof Action))return false;Action that=(Action)value;return c==that.c&&g==that.g&&Objects.equals(d,that.d)&&Objects.equals(n,that.n)&&Arrays.equals(o,that.o); }
        @Override public int hashCode() { return 31*Objects.hash(c,d,g,n)+Arrays.hashCode(o); }
    }
    public static final class ActionBuilder {
        public ActionType a; public Wns<Entry> b=Wns.n(Collections.emptyList());
        public Wns<String> p=Wns.n(Collections.emptyList()); public int[] c=new int[0]; public int f;
        public void q(Entry[] values) { b=Wns.n(Arrays.asList(values)); }
        public void v(String[] values) { p=Wns.n(Arrays.asList(values)); }
        public void n(int code, Intention intention, Object value) { q(new Entry[]{new Entry(code,intention,value,Integer.MAX_VALUE)}); }
        public void k(Action original) { a=original.c;b=Wns.n(original.d);p=Wns.n(original.n);c=original.o.clone();f=original.g; }
        public Action b() { Action action=new Action();action.c=a;action.d=Wns.n(b);action.n=Wns.n(p);action.o=c.clone();action.g=f;return action; }
    }
    public static final class Metadata {
        public int d; public Wns<Action> f=Wns.n(Collections.emptyList());
        public Wns<CharSequence> g=Wns.n(Collections.emptyList()); public int[] h=new int[0];
        public Metadata() {}
        public Metadata(int id) { d=id; }
        @Override public boolean equals(Object value) { if(!(value instanceof Metadata))return false;Metadata that=(Metadata)value;return d==that.d&&Objects.equals(f,that.f)&&Objects.equals(g,that.g)&&Arrays.equals(h,that.h); }
        @Override public int hashCode() { return 31*Objects.hash(d,f,g)+Arrays.hashCode(h); }
        public static Metadata toggle(int id,String label) { MetadataBuilder builder=new MetadataBuilder();builder.a=id;add(builder,ActionType.SLIDE_UP,"",new String[]{label});return builder.b(); }
        public Action a(ActionType type) { for(Action action:f) if(action.c==type)return action;return null; }
        public Action b(ActionType type) { Action exact=a(type);return exact!=null?exact:a(ActionType.PRESS); }
        public static Metadata actionWithKeyCode(int id,int code) { MetadataBuilder builder=new MetadataBuilder();builder.a=id;ActionBuilder action=new ActionBuilder();action.a=ActionType.PRESS;action.n(code,Intention.COMMIT,null);builder.v(action.b());return builder.b(); }
        public static Metadata key(int id,String label,String press,String[] tokens,String up,String down) {
            MetadataBuilder builder=new MetadataBuilder();builder.a=id;builder.w(new int[]{0x7f0b05e9},Arrays.asList(label));
            add(builder,ActionType.PRESS,press,new String[]{press});
            if(tokens!=null && tokens.length>0){ActionBuilder a=new ActionBuilder();a.a=ActionType.LONG_PRESS;a.f=42;Entry[] entries=new Entry[tokens.length];for(int n=0;n<tokens.length;n++)entries[n]=new Entry(-0x2719,Intention.COMMIT,tokens[n],Integer.MAX_VALUE);a.q(entries);a.v(tokens);builder.v(a.b());}
            if(up!=null)add(builder,ActionType.SLIDE_UP,up,new String[]{up});
            if(down!=null)add(builder,ActionType.SLIDE_DOWN,down,new String[]{down});
            return builder.b();
        }
        private static void add(MetadataBuilder builder,ActionType type,String text,String[] labels){ActionBuilder a=new ActionBuilder();a.a=type;a.n(-0x2719,Intention.COMMIT,text);a.v(labels);builder.v(a.b());}
    }
    public static final class MetadataBuilder {
        public int a; public final EnumMap<ActionType,Action> actions=new EnumMap<>(ActionType.class);
        public int[] ids=new int[0];public List<CharSequence> labels=new ArrayList<>();
        public void m(Metadata metadata){a=metadata.d;actions.clear();for(Action action:metadata.f)actions.put(action.c,action);ids=metadata.h.clone();labels=new ArrayList<>(metadata.g);}
        public void v(Action action){actions.put(action.c,action);}
        public void w(int[] values,List<CharSequence> texts){ids=values.clone();labels=new ArrayList<>(texts);}
        public Metadata b(){Metadata result=new Metadata();result.d=a;result.f=Wns.n(actions.values());result.g=Wns.n(labels);result.h=ids.clone();return result;}
    }
    public static class BasePreferences { public boolean enabled; public boolean x(int id,boolean fallback){return enabled;} }
    public static final class Preferences extends BasePreferences {
        private static final Preferences VALUE=new Preferences();
        public static Preferences I(Context context){return VALUE;}
        public static Preferences instance(){return VALUE;}
        public boolean throwOnWrite;public int writeAttempts;
        public static void reset(){VALUE.enabled=false;VALUE.throwOnWrite=false;VALUE.writeAttempts=0;}
        public void setSimplifiedEnabled(boolean enabled){this.enabled=enabled;}
        public boolean isSimplifiedEnabled(){return enabled;}
        public void setThrowOnWrite(boolean value){throwOnWrite=value;}
        public int getWriteAttempts(){return writeAttempts;}
        public void f(String key,boolean enabled){writeAttempts++;if(throwOnWrite)throw new IllegalStateException("fixture");this.enabled=enabled;}
    }
    public static final class Dispatcher {
        public Context b;public Preferences c;public Dispatcher(Context context,Preferences preferences){b=context;c=preferences;}
    }
}
