package com.emheal.tvinputs;

public class Hdmi2Activity extends HdmiActivity {
    @Override
    protected String inputId() {
        return Prefs.inputIdFor(Prefs.HDMI2);
    }
}
