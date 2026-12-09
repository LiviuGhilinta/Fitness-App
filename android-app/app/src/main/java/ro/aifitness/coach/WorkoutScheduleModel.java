package ro.aifitness.coach;

import android.app.Application;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WorkoutScheduleModel extends AndroidViewModel {
    record State(String owner, JSONObject plan, boolean generating, boolean loading,
                 String error, boolean missingProfile) {}

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private int version;

    public WorkoutScheduleModel(Application app) { super(app); }
    LiveData<State> state() { return state; }

    void load(String owner, boolean generate) {
        State old = state.getValue();
        if (generate && old != null && old.loading() && owner.equals(old.owner())) return;
        int request = ++version;
        state.setValue(new State(owner, null, generate, true, null, false));
        io.execute(() -> {
            State next;
            try {
                JSONObject plan = generate ? WorkoutClient.generate(getApplication(), owner)
                        : WorkoutClient.latest(getApplication(), owner);
                next = new State(owner, plan, generate, false, null, false);
            } catch (IOException e) {
                boolean missingProfile = generate && e instanceof ApiClient.ApiException
                        && ((ApiClient.ApiException) e).getStatusCode() == 404;
                next = new State(owner, null, generate, false, e.getMessage() == null
                        ? "Programul de antrenament nu a putut fi încărcat." : e.getMessage(), missingProfile);
            }
            State result = next;
            main.post(() -> {
                if (request == version) state.setValue(result);
            });
        });
    }

    @Override protected void onCleared() {
        version++;
        io.shutdownNow();
        super.onCleared();
    }
}
