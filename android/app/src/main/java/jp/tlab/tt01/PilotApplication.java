package jp.tlab.tt01;
import android.app.Application;
public final class PilotApplication extends Application {
    @Override public void onCreate(){super.onCreate();AutoJournal.start(this);}
}
