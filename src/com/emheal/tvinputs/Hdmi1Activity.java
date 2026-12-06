package com.emheal.tvinputs;

public class Hdmi1Activity extends HdmiActivity {
    @Override
    protected String inputId() {
        return Prefs.inputIdFor(Prefs.HDMI1);
    }
}
