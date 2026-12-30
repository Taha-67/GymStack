package in.ironline.ui;

import in.ironline.model.GymData;
import in.ironline.model.WorkspaceSettings;
import in.ironline.persistence.FileGymStore;
import in.ironline.service.DemoData;
import in.ironline.service.GymService;
import in.ironline.service.Formats;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class GymApp extends Application {
    private static final String STYLESHEET = Objects.requireNonNull(GymApp.class.getResource("gymstack.css")).toExternalForm();
    static final String SAGE_STYLESHEET = Objects.requireNonNull(GymApp.class.getResource("sage.css")).toExternalForm();

    static {
        for (String fontFile : new String[]{"Inter-Regular.ttf", "Inter-Medium.ttf", "Inter-SemiBold.ttf"}) {
            try (var stream = GymApp.class.getResourceAsStream("fonts/" + fontFile)) {
                if (stream != null) Font.loadFont(stream, 13);
            } catch (IOException ignored) {
            }
        }
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor(action -> {
        Thread thread = new Thread(action, "gymstack-file-worker");
        thread.setDaemon(true);
        return thread;
    });
    private final Clock clock = Clock.systemDefaultZone();
    private Path directory;
    private Stage stage;
    private Scene scene;
    private WindowPreferences placement;
    private volatile AutoCloseable lock;
    private Shell shell;
    private FileGymStore store;
    private in.ironline.persistence.OperationsStore operations;
    private GymService service;
    private volatile WorkspaceSettings settings = WorkspaceSettings.defaults(true);
    private boolean demo;
    private boolean liveLocked;
    private boolean ownerSetup;
    private javafx.animation.Timeline sessionWatch;
    private volatile in.ironline.persistence.OperationsStore.Session activeSession;
    private javafx.scene.layout.BorderPane restrictedOperations;
    private boolean busy;
    private volatile FileGymStore pendingUnlockedLiveStore;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        start(stage, Path.of(getParameters().getNamed().getOrDefault("data-dir", "data")));
    }

    void start(Stage stage, Path dataDirectory) {
        this.stage = stage;
        directory = dataDirectory.toAbsolutePath().normalize();
        stage.setTitle("GymStack — Gym Management System");
        var icon = Glyph.mark(64);
        new Scene(icon, 64, 64).getStylesheets().add(STYLESHEET);
        icon.applyCss();
        icon.layout();
        SnapshotParameters transparent = new SnapshotParameters();
        transparent.setFill(Color.TRANSPARENT);
        stage.getIcons().add(icon.snapshot(transparent, null));
        stage.setMinWidth(960);
        stage.setMinHeight(600);
        stage.setOnCloseRequest(event -> {
            if (busy) {
                event.consume();
                if (shell != null) shell.notice("Please wait for the current file operation to finish.", false);
            }
        });
        ProgressIndicator progress = new ProgressIndicator();
        progress.setMaxSize(28, 28);
        VBox loading = new VBox(14, Glyph.mark(42), Ui.label("Opening GymStack", "section-title"), progress);
        loading.setAlignment(Pos.CENTER);
        scene = new Scene(loading, Color.web("#101213"));
        scene.getStylesheets().add(STYLESHEET);
        stage.setScene(scene);
        placement = new WindowPreferences(stage, directory.resolve("window.properties"));
        stage.setOnHiding(event -> {
            if (lock != null) placement.save();
        });
        placement.show();
        applyAppearance(scene.getStylesheets());
        WindowsCaption.style(stage.getTitle());
        sessionWatch = new javafx.animation.Timeline(new javafx.animation.KeyFrame(
                javafx.util.Duration.seconds(5), event -> {
                    if (!busy && !demo && activeSession != null && !operations.isSessionValid(activeSession))
                        lockLive("Your session ended. Sign in again to continue.");
                }));
        sessionWatch.setCycleCount(javafx.animation.Animation.INDEFINITE);
        sessionWatch.play();
        load();
    }

    boolean sageAppearance() { return placement != null && placement.sage(); }

    void setSageAppearance(boolean sage) {
        placement.setSage(sage);
        applyAppearance(scene.getStylesheets());
    }

    void applyAppearance(javafx.collections.ObservableList<String> stylesheets) {
        if (!stylesheets.contains(STYLESHEET)) stylesheets.add(STYLESHEET);
        if (sageAppearance()) {
            if (!stylesheets.contains(SAGE_STYLESHEET)) stylesheets.add(SAGE_STYLESHEET);
        } else {
            stylesheets.remove(SAGE_STYLESHEET);
        }
    }

    private void load() {
        load(false);
    }

    private void load(boolean showStaffCredentials) {
        Path marker = directory.resolve("workspace.txt");
        boolean[] startingDemoRef = {true};
        runRaw(() -> {
            if (lock == null) lock = FileGymStore.lockDirectory(directory);
            boolean startingDemo = !Files.exists(marker) || !"live".equals(Files.readString(marker).strip());
            startingDemoRef[0] = startingDemo;
            if (!startingDemo) {
                var live = new FileGymStore(directory, false);
                if (!Files.exists(live.databaseFile()) && !Files.exists(live.legacyFile())) {
                    throw new IOException("The selected Live database is missing. Recover a separate copy from a verified backup.");
                }
            }
            return open(startingDemo);
        }, workspace -> {
            use(workspace);
            shell = new Shell(this);
            renderWorkspace();
            showPendingRecoveryKeyIfPresent();
            if (showStaffCredentials && !demo) shell.openOperations();
            if (workspace.settingsUnreadable()) shell.notice("Workspace settings could not be read. Defaults are in use.", true);
            else if (workspace.backupWarning() != null) shell.notice(workspace.backupWarning(), true);
        }, failure -> {
            if (failure instanceof FileGymStore.WorkspaceKeyRequiredException keyReq) {
                Forms.workspaceKeyDialog(this, startingDemoRef[0], keyReq, () -> {
                    load(showStaffCredentials);
                }, this::switchToDemoFromError, msg -> startupError(msg, startingDemoRef[0]));
            } else {
                String msg = failure.getMessage() == null ? "The operation could not finish." : failure.getMessage();
                startupError(msg, startingDemoRef[0]);
            }
        });
    }

    private void startupError(String message, boolean startingDemo) {
        startupError(message, startingDemo, this::load);
    }

    private void startupError(String message, boolean startingDemo, Runnable retryOpen) {
        Button retry = Ui.button("Try again", Glyph.RENEW, "primary", retryOpen);
        var actions = new javafx.scene.layout.FlowPane(8, 8, retry);
        if (startingDemo) actions.getChildren().add(Ui.button("Restore Demo backup…", null, "secondary",
                () -> Forms.startupRestoreDialog(this, true)));
        else {
            actions.getChildren().addAll(
                    Ui.button("Recover a Live copy…", Glyph.KEY, "secondary", () -> Forms.recoverLiveCopy(this)),
                    Ui.button("Open Demo workspace", null, "secondary", this::switchToDemoFromError));
        }
        Label failure = Ui.wrapped(message, "form-error");
        scene.setRoot(AuthView.screen(AuthView.header("Workspace access",
                        Ui.button("Close GymStack", null, "secondary", Platform::exit)),
                AuthView.card(startingDemo ? "Demo workspace unavailable" : "Live workspace unavailable",
                        startingDemo ? "Try opening Demo again or restore a Demo backup."
                                : "You can recover an encrypted backup into a separate workspace.",
                        failure, actions)));
        AuthView.focus(retry);
    }

    private Workspace open(boolean demo) throws IOException, in.ironline.model.GymException {
        FileGymStore nextStore;
        if (!demo && pendingUnlockedLiveStore != null) {
            nextStore = pendingUnlockedLiveStore;
            pendingUnlockedLiveStore = null;
        } else {
            nextStore = new FileGymStore(directory, demo);
        }
        WorkspaceSettings defaults = WorkspaceSettings.defaults(demo);
        boolean settingsFallbackWarning = false;
        var activeRef = new java.util.concurrent.atomic.AtomicReference<>(defaults);
        FileGymStore.WorkspaceState preLoaded = nextStore.loadWorkspace();
        if (preLoaded != null && preLoaded.settings() != null) {
            activeRef.set(preLoaded.settings());
        } else if (Files.exists(settingsPath(demo))) {
            try {
                activeRef.set(WorkspaceSettings.load(settingsPath(demo), defaults));
            } catch (IOException unreadable) {
                settingsFallbackWarning = true;
            }
        }
        LocalDate initialToday = LocalDate.now(clock.withZone(activeRef.get().zoneId()));
        GymService service = new GymService(nextStore, clock,
                demo ? DemoData.create(initialToday) : new GymData(), activeRef::get);
        FileGymStore.WorkspaceState loaded = preLoaded != null ? preLoaded : nextStore.loadWorkspace();
        WorkspaceSettings resolvedSettings = loaded != null && loaded.settings() != null ? loaded.settings() : defaults;
        activeRef.set(resolvedSettings);
        settingsFallbackWarning = settingsFallbackWarning || (loaded != null && loaded.settingsFallbackWarning());
        if (demo && !settingsFallbackWarning) {
            try {
                resolvedSettings.save(settingsPath(true));
            } catch (IOException ignored) {
                // SQLite holds the authoritative settings copy.
            }
        }
        String backupWarning = loaded != null ? loaded.statusWarning() : null;
        try {
            nextStore.ensureRollingBackup();
        } catch (IOException backupFailure) {
            String backupMsg = "Automatic backup warning: " + backupFailure.getMessage();
            backupWarning = backupWarning == null ? backupMsg : backupWarning + " · " + backupMsg;
        }
        var operations = new in.ironline.persistence.OperationsStore(nextStore, clock, demo);
        boolean setup = !demo && operations.needsOwner();
        if (!demo && !setup) operations.markExistingOwnerEnrollment();
        return new Workspace(demo, nextStore, service, activeRef, settingsFallbackWarning, backupWarning, setup);
    }

    private void use(Workspace workspace) {
        if (operations != null) operations.signOut(activeSession);
        if (this.store != null && this.store != workspace.store()) {
            this.store.lockWorkspaceKey();
        }
        demo = workspace.demo();
        liveLocked = !demo;
        ownerSetup = workspace.ownerSetup();
        activeSession = null;
        store = workspace.store();
        operations = new in.ironline.persistence.OperationsStore(store, clock, demo);
        service = workspace.service();
        if (!demo) {
            var workspaceOperations = operations;
            service.protectLive(scope -> workspaceOperations.requireScope(
                    activeSession, scope == GymService.AccessScope.OWNER),
                    () -> workspaceOperations.renewalActor(activeSession));
        }
        activeSettingsRef = workspace.settingsRef();
        settings = activeSettingsRef.get();
        Formats.configure(settings);
    }

    private java.util.concurrent.atomic.AtomicReference<WorkspaceSettings> activeSettingsRef =
            new java.util.concurrent.atomic.AtomicReference<>(WorkspaceSettings.defaults(true));

    private Path settingsPath(boolean demo) {
        return directory.resolve(demo ? "demo-settings.properties" : "live-settings.properties");
    }

    WorkspaceSettings settings() { return service.settings(); }

    ZoneId workspaceZone() {
        if (!demo && !operations.isSessionValid(activeSession)) {
            throw new IllegalStateException("Sign in to access the Live workspace time zone.");
        }
        return settings.zoneId();
    }

    FileGymStore store() {
        try {
            requireOwnerOperation();
        } catch (IOException | in.ironline.model.GymException denied) {
            throw new IllegalStateException(denied.getMessage(), denied);
        }
        return store;
    }

    void saveSettings(WorkspaceSettings updated) throws IOException, in.ironline.model.GymException {
        if (!demo) operations.requireScope(activeSession, true);
        String mirrorWarning = store.saveSettings(updated);
        settings = updated;
        activeSettingsRef.set(updated);
        Formats.configure(updated);
        String backupWarning = null;
        try {
            store.ensureRollingBackup();
        } catch (IOException backupFailure) {
            backupWarning = "Automatic backup warning: " + backupFailure.getMessage();
        }
        String nonFatalWarning = mirrorWarning != null ? mirrorWarning : backupWarning;
        if (nonFatalWarning != null) {
            Platform.runLater(() -> {
                if (shell != null) shell.notice(nonFatalWarning, true);
            });
        }
    }

    void restoreWorkspaceBackup(Path source) throws IOException, in.ironline.model.GymException {
        restoreWorkspaceBackup(source, null);
    }

    void restoreWorkspaceBackup(Path source, char[] backupCredential) throws IOException, in.ironline.model.GymException {
        if (!demo) operations.requireScope(activeSession, true);
        FileGymStore.WorkspaceState restored = demo
                ? store.restoreBackup(source, backupCredential)
                : operations.restoreLiveBackup(activeSession, source, backupCredential);
        if (demo) service.reload();
        if (restored.settings() != null) {
            settings = restored.settings();
            activeSettingsRef.set(settings);
            Formats.configure(settings);
        }
        String backupWarning = null;
        try {
            store.ensureRollingBackup();
        } catch (IOException backupFailure) {
            backupWarning = "Automatic backup warning: " + backupFailure.getMessage();
        }
        if (!demo) Platform.runLater(this::lockLive);
        String nonFatalWarning = restored.statusWarning() != null ? restored.statusWarning() : backupWarning;
        if (nonFatalWarning != null) {
            Platform.runLater(() -> {
                if (shell != null) shell.notice(nonFatalWarning, true);
            });
        }
    }

    void setPendingUnlockedLiveStore(FileGymStore unlockedStore) {
        if (this.pendingUnlockedLiveStore != null && this.pendingUnlockedLiveStore != unlockedStore) {
            this.pendingUnlockedLiveStore.lockWorkspaceKey();
        }
        this.pendingUnlockedLiveStore = unlockedStore;
    }

    void restoreStartupBackup(boolean targetDemo, Path source, Runnable onSuccess, Consumer<String> onFailure) {
        restoreStartupBackup(targetDemo, source, null, onSuccess, onFailure);
    }

    void restoreStartupBackup(boolean targetDemo, Path source, char[] backupCredential,
                              Runnable onSuccess, Consumer<String> onFailure) {
        if (!targetDemo) {
            if (backupCredential != null) java.util.Arrays.fill(backupCredential, '\0');
            onFailure.accept("Live backup replacement requires an authenticated workspace Owner.");
            return;
        }
        run(() -> {
            if (lock == null) lock = FileGymStore.lockDirectory(directory);
            FileGymStore recovery = new FileGymStore(directory, targetDemo);
            try {
                recovery.restoreBackup(source, backupCredential);
            } finally {
                if (backupCredential != null) java.util.Arrays.fill(backupCredential, '\0');
                recovery.lockWorkspaceKey();
            }
            return null;
        }, ignored -> {
            if (onSuccess != null) onSuccess.run();
            load();
        }, message -> {
            if (backupCredential != null) java.util.Arrays.fill(backupCredential, '\0');
            if (onFailure != null) onFailure.accept(message);
        });
    }

    private void switchToDemoFromError() {
        run(() -> {
            if (lock == null) lock = FileGymStore.lockDirectory(directory);
            writeWorkspaceMarker(true);
            return null;
        }, ignored -> load(), message -> startupError(message, false));
    }

    void switchWorkspace() {
        boolean target = !demo;
        runRaw(() -> {
            Workspace next = open(target);
            writeWorkspaceMarker(target);
            return next;
        }, next -> {
            use(next);
            shell.workspaceChanged();
            renderWorkspace();
            showPendingRecoveryKeyIfPresent();
            if (next.settingsUnreadable()) shell.notice("Workspace settings could not be read. Defaults are in use.", true);
            else if (next.backupWarning() != null) shell.notice(next.backupWarning(), true);
        }, failure -> {
            if (!target && failure instanceof FileGymStore.WorkspaceKeyRequiredException keyReq) {
                Forms.workspaceKeyDialog(this, false, keyReq, this::switchWorkspace, null,
                        msg -> startupError(msg, false, this::switchWorkspace));
                return;
            }
            String message = failure.getMessage() == null ? "The operation could not finish." : failure.getMessage();
            if (!target) startupError(message, false, this::switchWorkspace);
            else if (liveLocked) renderLockedWorkspace(message);
            else shell.notice(message, true);
        });
    }

    private void showPendingRecoveryKeyIfPresent() {
        if (store == null || demo) return;
        char[] recoveryKey = store.consumePendingRecoveryKey();
        if (recoveryKey != null) {
            Forms.showGeneratedRecoveryKeyDialog(this, "Save your Live Recovery Key",
                    "Your Live workspace is now encrypted with ChaCha20-Poly1305. "
                            + "Store this Recovery Key somewhere safe offline — it is required to unlock your Live database or backups on another computer or user account.",
                    recoveryKey);
        }
    }

    boolean liveLocked() { return liveLocked; }

    boolean canManageWorkspace() {
        return demo || (activeSession != null && activeSession.staff().role() == in.ironline.persistence.OperationsStore.Role.OWNER);
    }

    String ownerActor() throws IOException, in.ironline.model.GymException {
        if (demo) return "Demo owner";
        var session = activeSession;
        operations.requireOwnerAccess(session);
        return session.staff().username();
    }

    void requireOwnerOperation() throws IOException, in.ironline.model.GymException {
        if (!demo) operations.requireScope(activeSession, true);
    }

    void requireStaffOperation() throws IOException, in.ironline.model.GymException {
        if (!demo) operations.requireScope(activeSession, false);
    }

    void auditProtected(String event, String subject) {
        if (demo || activeSession == null) return;
        try {
            operations.auditIfProtected(activeSession, event, subject);
        } catch (IOException | in.ironline.model.GymException ignored) {
        }
    }

    in.ironline.persistence.OperationsStore.Session activeSession() { return activeSession; }

    void setActiveSession(in.ironline.persistence.OperationsStore.Session session) {
        if (activeSession != session) operations.signOut(activeSession);
        activeSession = session;
        if (session != null && !demo) ownerSetup = false;
    }

    void lockLive() {
        lockLive("");
    }

    void switchLiveAccount() {
        lockLive("Sign in with the staff account you want to use.");
        javafx.application.Platform.runLater(() -> {
            if (!busy && !demo && liveLocked && activeSession == null) openLiveCredentials();
        });
    }

    private void lockLive(String message) {
        if (demo) return;
        auditProtected("Workspace locked", "Live workspace");
        liveLocked = true;
        setActiveSession(null);
        shell.closeOperations();
        for (var window : java.util.List.copyOf(javafx.stage.Window.getWindows())) {
            if (window != stage) window.hide();
        }
        store.lockWorkspaceKey();
        shell = new Shell(this);
        renderLockedWorkspace(message);
    }

    void restrictToOperations() {
        if (demo) return;
        liveLocked = true;
        var page = shell.operationsPage();
        var identity = activeSession == null ? "Live workspace" : "Live workspace · " + activeSession.staff().role();
        var header = AuthView.header(identity,
                Ui.button("Open Demo workspace", null, "secondary", this::switchWorkspace));
        if (restrictedOperations != null) {
            if (restrictedOperations.getCenter() != page) restrictedOperations.setCenter(page);
            restrictedOperations.setTop(header);
            return;
        }
        shell.detachOperationsPage();
        restrictedOperations = new javafx.scene.layout.BorderPane(page);
        restrictedOperations.getStyleClass().add("auth-shell");
        restrictedOperations.setTop(header);
        scene.setRoot(restrictedOperations);
    }

    private void detachRestrictedOperations() {
        if (restrictedOperations == null) return;
        restrictedOperations.setCenter(null);
        restrictedOperations = null;
    }

    void unlockLive(in.ironline.persistence.OperationsStore.Session session, Consumer<String> onFailure) {
        run(() -> { operations.requireOwnerAccess(session); return null; }, ignored -> {
            activeSession = session;
            liveLocked = false;
            auditProtected("Workspace unlocked", "Live workspace");
            renderWorkspace();
            shell.ownerUnlocked();
        }, onFailure);
    }

    private void renderWorkspace() {
        detachRestrictedOperations();
        if (liveLocked) renderLockedWorkspace("");
        else {
            scene.setRoot(shell.root());
            shell.refresh();
        }
    }

    private void renderLockedWorkspace(String message) {
        detachRestrictedOperations();
        Button staff = Ui.button(ownerSetup ? "Set up Owner" : "Staff sign-in",
                ownerSetup ? Glyph.MEMBERS : Glyph.LOCK, "primary", this::openLiveCredentials);
        staff.setId("live-entry-action");
        Button demoEntry = Ui.button("Open Demo workspace", Glyph.ARROW, "secondary", this::switchWorkspace);
        Label status = Ui.wrapped(message, "preview");
        status.setManaged(!message.isBlank());
        status.setVisible(!message.isBlank());
        VBox alternate = new VBox(9, Ui.label("Demo workspace", "auth-field-label"),
                Ui.wrapped("Explore sample records in a separate workspace.", "auth-description"), demoEntry);
        alternate.getStyleClass().add("auth-alternate");
        scene.setRoot(AuthView.screen(AuthView.header("Workspace access"),
                AuthView.card(ownerSetup ? "Set up your Live workspace" : "Live workspace locked",
                        ownerSetup ? "Create the first Owner account to manage gym records and staff access."
                                : "Sign in with your staff account to open your assigned tools.",
                        status, staff, alternate)));
        AuthView.focus(staff);
    }

    private void openLiveCredentials() {
        if (store.isKeyUnlocked()) {
            shell.openOperations();
            return;
        }
        load(true);
    }

    private void writeWorkspaceMarker(boolean targetDemo) throws IOException {
        Path marker = directory.resolve("workspace.txt");
        Path pending = Files.createTempFile(directory, "workspace-", ".tmp");
        try {
            Files.writeString(pending, targetDemo ? "demo" : "live");
            Files.move(pending, marker, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    <T> void run(Callable<T> action, Consumer<T> success, Consumer<String> failure) {
        runRaw(action, success, problem ->
                failure.accept(problem.getMessage() == null ? "The operation could not finish." : problem.getMessage()));
    }

    <T> void runRaw(Callable<T> action, Consumer<T> success, Consumer<Throwable> failure) {
        if (busy) return;
        busy = true;
        if (shell != null) shell.setBusy(true);
        if (restrictedOperations != null) restrictedOperations.setDisable(true);
        var entryRoot = scene.getRoot();
        boolean entryBusy = entryRoot.getStyleClass().contains("auth-shell");
        if (entryBusy) entryRoot.setDisable(true);
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return action.call(); }
        };
        task.setOnSucceeded(event -> {
            if (entryBusy) entryRoot.setDisable(false);
            finishJob();
            success.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            if (entryBusy) entryRoot.setDisable(false);
            finishJob();
            failure.accept(task.getException());
        });
        worker.execute(task);
    }

    private void finishJob() {
        busy = false;
        if (shell != null) shell.setBusy(false);
        if (restrictedOperations != null) restrictedOperations.setDisable(false);
    }

    Stage stage() { return stage; }
    Path dataDirectory() { return directory; }
    GymService service() { return service; }
    in.ironline.persistence.OperationsStore operations() { return operations; }
    boolean demo() { return demo; }

    @Override
    public void stop() throws Exception {
        if (sessionWatch != null) sessionWatch.stop();
        if (operations != null) operations.signOut(activeSession);
        if (pendingUnlockedLiveStore != null) pendingUnlockedLiveStore.lockWorkspaceKey();
        if (store != null) store.lockWorkspaceKey();
        worker.shutdown();
        if (lock != null) lock.close();
    }

    private record Workspace(boolean demo, FileGymStore store, GymService service,
                             java.util.concurrent.atomic.AtomicReference<WorkspaceSettings> settingsRef,
                             boolean settingsUnreadable, String backupWarning, boolean ownerSetup) {}
}
