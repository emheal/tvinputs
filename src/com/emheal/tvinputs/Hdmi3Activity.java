package com.emheal.tvinputs;

public class Hdmi3Activity extends HdmiActivity {
    @Override
    protected String inputId() {
        return Prefs.inputIdFor(Prefs.HDMI3);
    }
}
