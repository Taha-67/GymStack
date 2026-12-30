package in.ironline.service;

import in.ironline.model.GymData;
import in.ironline.model.WorkspaceSettings;
import in.ironline.persistence.GymStore;

import java.io.IOException;
import java.time.Clock;
import java.util.function.Supplier;

/** Supplies explicit fixture access for storage and business-rule tests. */
public final class FixtureServices {
    private FixtureServices() {}

    public static GymService service(GymStore store, Clock clock, GymData initial) throws IOException {
        return service(store, clock, initial, () -> WorkspaceSettings.defaults(false));
    }

    public static GymService service(GymStore store, Clock clock, GymData initial,
                                     Supplier<WorkspaceSettings> settings) throws IOException {
        GymService service = new GymService(store, clock, initial, settings);
        service.setAccessGuard(scope -> {});
        return service;
    }
}
