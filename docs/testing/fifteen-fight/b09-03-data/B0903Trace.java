package mighty.ai.preparation;
import java.util.logging.*;
public class B0903Trace { public static void main(String[] args) {var l=Logger.getLogger("mighty.ai.contract");l.setLevel(Level.FINE);l.setUseParentHandlers(false);var h=new ConsoleHandler();h.setLevel(Level.FINE);l.addHandler(h);B0903Probe.trace(B0903Probe.H17);}}
