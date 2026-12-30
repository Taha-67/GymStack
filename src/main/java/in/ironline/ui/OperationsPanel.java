package in.ironline.ui;

import in.ironline.model.GymException;
import in.ironline.model.Plan;
import in.ironline.model.Trainer;
import in.ironline.persistence.OperationsStore;
import in.ironline.persistence.OperationsStore.*;
import in.ironline.service.CsvCodec;
import in.ironline.service.Formats;
import in.ironline.service.GymService;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

final class OperationsPanel {
    private enum View {
        ATTENDANCE("Attendance"), HISTORY("Attendance history"), SCHEDULE("Trainer schedules"),
        RENEWALS("Renewals"), STAFF("Staff"), AUDIT("Audit history");

        private final String label;
        View(String label) { this.label = label; }
    }

    private final GymApp app;
    private final Shell shell;
    private final OperationsStore store;
    private final ScrollPane page = new ScrollPane();
    private boolean active;
    private final VBox body = new VBox(10);
    private final VBox content = new VBox(11);
    private final Node operationsHeading;
    private final Label error = AuthView.feedback();
    private Session session;
    private View view;
    private LocalDate from;
    private LocalDate through;

    OperationsPanel(GymApp app, Shell shell) {
        this.app = app;
        this.shell = shell;
        store = app.operations();
        operationsHeading = new PageHero("Operations", "Workspace tools and staff account",
                null, page, content).section();
        showOperationsContent();
        body.getStyleClass().add("operations-content");
        page.setId("page-operations");
        page.getStyleClass().add("dashboard-scroll");
        page.setContent(content);
        page.setFitToWidth(true);
        page.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        Ui.keepViewportLive(page);

    }

    Node open() {
        if (active) return page;
        active = true;
        if (app.demo()) {
            run(() -> { store.initializeDemo(shell.today(), zone()); return null; }, ignored -> demoAccounts());
        } else {
            session = app.activeSession();
            if (session == null) run(store::needsOwner, this::credentials);
            else select(session.staff().role() == Role.TRAINER ? View.SCHEDULE : View.ATTENDANCE);
        }
        return page;
    }

    void close() {
        active = false;
        if (app.demo()) store.signOut(session);
        session = null;
    }

    void ownerUnlocked() {
        if (session != null) refresh();
    }

    private void demoAccounts() {
        body.getChildren().setAll(Ui.wrapped("Choose a sample role to see its permitted operations.", "muted"), error);
        FlowPane roles = new FlowPane(8, 8);
        for (Role role : Role.values()) {
            roles.getChildren().add(Ui.button("Continue as " + role, null, "secondary",
                    () -> run(() -> store.demoSession(role), this::signedIn)));
        }
        body.getChildren().add(1, roles);
    }

    private void showOperationsContent() {
        content.getStyleClass().setAll("primary-page", "record-page");
        content.getChildren().setAll(operationsHeading, body);
        page.getStyleClass().remove("auth-scroll");
        page.setFitToHeight(false);
    }

    private void credentials(boolean setup) {
        body.getChildren().clear();
        content.getStyleClass().setAll("auth-content");
        if (!page.getStyleClass().contains("auth-scroll")) page.getStyleClass().add("auth-scroll");
        page.setFitToHeight(true);
        TextField username = Ui.field("", "");
        username.setId("staff-username");
        TextField display = Ui.field("", "");
        display.setId("staff-display-name");
        PasswordField password = new PasswordField();
        password.setId("staff-password");
        PasswordField confirmation = new PasswordField();
        confirmation.setId("staff-password-confirmation");
        Label rules = Ui.wrapped("Use 12–256 characters.", "auth-description");
        String action = setup ? "Create owner account" : "Sign in";
        Button submit = Ui.button(action, Glyph.ARROW, "primary", () -> {});
        submit.setOnAction(event -> {
            error.setText("");
            String login = username.getText().strip();
            String name = display.getText().strip();
            if (login.isEmpty()) {
                showCredentialError("Enter your username.", username);
                return;
            }
            if (setup && !login.matches("[A-Za-z0-9][A-Za-z0-9._-]{2,47}")) {
                showCredentialError("Use 3–48 letters, numbers, dots, underscores or hyphens. Start with a letter or number.", username);
                return;
            }
            if (setup && (name.isEmpty() || name.length() > 60)) {
                showCredentialError("Enter a display name of up to 60 characters.", display);
                return;
            }
            if (password.getText().isEmpty()) {
                showCredentialError("Enter your password.", password);
                return;
            }
            if (setup && !validNewPassword(password, confirmation, error)) return;
            char[] secret = password.getText().toCharArray();
            password.clear();
            confirmation.clear();
            submit.setText(setup ? "Creating account…" : "Signing in…");
            run(() -> {
                try {
                    return setup ? store.enrollOwner(login, name, secret)
                            : new OwnerEnrollment(store.signIn(login, secret), null);
                } finally {
                    Arrays.fill(secret, '\0');
                }
            }, enrollment -> {
                signedIn(enrollment.session());
                if (enrollment.recoveryCode() != null) showOwnerRecoveryCode(enrollment.recoveryCode());
            }, failure -> {
                submit.setText(action);
                showCredentialError(failure, password);
            });
        });
        submit.setId("staff-auth-submit");
        submit.setDefaultButton(true);
        VBox fields = new VBox(11, AuthView.field("Username", username));
        if (setup) fields.getChildren().add(AuthView.field("Display name", display));
        fields.getChildren().add(AuthView.field("Password", password));
        if (setup) fields.getChildren().addAll(rules, AuthView.field("Confirm password", confirmation));
        VBox card = AuthView.card(setup ? "Create the Owner account" : "Staff sign-in",
                setup ? "The Owner manages staff access and Live workspace settings."
                        : "Use the individual account assigned to you for this Live workspace.",
                error, fields, submit);
        if (!setup) {
            Button recovery = Ui.button("Recover Owner password", Glyph.KEY, "secondary", () -> ownerRecoveryDialog(false));
            recovery.getStyleClass().add("auth-recovery-action");
            card.getChildren().add(recovery);
        }
        content.getChildren().setAll(card);
        username.setOnAction(event -> (setup ? display : password).requestFocus());
        display.setOnAction(event -> password.requestFocus());
        password.setOnAction(event -> { if (setup) confirmation.requestFocus(); else submit.fire(); });
        confirmation.setOnAction(event -> submit.fire());
        AuthView.focus(username);
    }

    private void showCredentialError(String message, Control field) {
        error.setText(message);
        field.requestFocus();
    }

    private static boolean validNewPassword(PasswordField password, PasswordField confirmation, Label feedback) {
        String value = password.getText();
        if (value.length() < 12 || value.length() > 256) {
            feedback.setText("Use a password with 12–256 characters.");
            password.requestFocus();
            return false;
        }
        if (!value.equals(confirmation.getText())) {
            feedback.setText("The passwords do not match.");
            confirmation.requestFocus();
            return false;
        }
        return true;
    }

    private void signedIn(Session signedIn) {
        session = signedIn;
        app.setActiveSession(signedIn);
        if (!app.demo() && signedIn.staff().role() != Role.OWNER) app.restrictToOperations();
        select(signedIn.staff().role() == Role.TRAINER ? View.SCHEDULE : View.ATTENDANCE);
    }

    private void select(View selected) {
        showOperationsContent();
        view = selected;
        from = selected == View.SCHEDULE ? shell.today() : shell.today().minusDays(6);
        through = selected == View.SCHEDULE ? shell.today().plusDays(6) : shell.today();
        refresh();
    }

    private void refresh() {
        FlowPane tabs = new FlowPane(6, 6);
        tabs.getStyleClass().add("auth-role-tabs");
        List<View> visible = switch (session.staff().role()) {
            case OWNER -> List.of(View.values());
            case FRONT_DESK -> List.of(View.ATTENDANCE, View.HISTORY, View.SCHEDULE, View.RENEWALS);
            case TRAINER -> List.of(View.SCHEDULE);
        };
        for (View tab : visible) {
            Button navigation = Ui.button(tab.label, null, tab == view ? "primary" : "secondary", () -> select(tab));
            if (tab == view) navigation.setAccessibleHelp("Current section");
            tabs.getChildren().add(navigation);
        }
        var role = Ui.label(session.staff().role().toString(), "auth-role");
        var identity = new VBox(4, Ui.wrapped(session.staff().name(), "emphasis"), role);
        identity.setMinWidth(140);
        identity.setMaxWidth(260);
        var actions = Ui.row(8);
        var account = Ui.row(14, identity, Ui.space(), actions);
        account.getStyleClass().add("auth-account");
        if (!app.demo()) {
            if (app.liveLocked() && session.staff().role() == Role.OWNER) {
                actions.getChildren().add(Ui.button("Unlock workspace", Glyph.LOCK, "primary",
                        () -> app.unlockLive(session, error::setText)));
            }
            var accountMenu = new MenuButton("Account");
            accountMenu.getStyleClass().add("auth-account-menu");
            accountMenu.setAccessibleText("Account for " + session.staff().name() + ", " + session.staff().role());
            var change = new MenuItem("Change password…");
            change.setOnAction(event -> showChangePassword());
            accountMenu.getItems().add(change);
            if (session.staff().role() == Role.OWNER) {
                var recovery = new MenuItem("Owner recovery code…");
                recovery.setOnAction(event -> ownerRecoveryDialog(true));
                accountMenu.getItems().add(recovery);
            }
            var switchAccount = new MenuItem("Switch staff account…");
            switchAccount.setOnAction(event -> app.switchLiveAccount());
            accountMenu.getItems().add(switchAccount);
            actions.getChildren().add(accountMenu);
        }
        actions.getChildren().add(Ui.button("Sign out", null, "secondary", () -> {
            if (app.demo()) {
                app.setActiveSession(null);
                session = null;
                demoAccounts();
            } else app.lockLive();
        }));
        body.getChildren().setAll(account, tabs, error);
        switch (view) {
            case ATTENDANCE -> run(() -> store.visits(session, null, null, true), this::attendance);
            case HISTORY -> dateRange(() -> run(() -> store.visits(session, start(), end(), false), this::history));
            case SCHEDULE -> dateRange(() -> run(() -> store.schedule(session, start(), end()), this::schedule));
            case RENEWALS -> run(() -> { store.requireRenewalAccess(session); return null; }, ignored -> renewals());
            case STAFF -> run(() -> store.staff(session), this::staff);
            case AUDIT -> dateRange(() -> run(() -> store.activity(session, start(), end()), this::audit));
        }
    }

    private void dateRange(Runnable load) {
        DatePicker first = Ui.date(from);
        DatePicker last = Ui.date(through);
        body.getChildren().add(new FlowPane(8, 6, field("From", first), field("Through", last),
                Ui.button("Apply", Glyph.CHECK, "secondary", () -> {
                    try {
                        LocalDate a = Ui.readDate(first);
                        LocalDate b = Ui.readDate(last);
                        if (a == null || b == null || b.isBefore(a)) throw new GymException("Choose a valid date range.");
                        from = a;
                        through = b;
                        refresh();
                    } catch (GymException failure) {
                        error.setText(failure.getMessage());
                    }
                })));
        load.run();
    }

    private void attendance(List<Visit> visits) {
        ComboBox<GymService.Lookup> member = Ui.choice(app.service().attendanceMembers(), "Choose a member", GymService.Lookup::name);
        Button checkIn = Ui.button("Check in", Glyph.CHECK, "primary", () -> {
            GymService.Lookup selected = member.getValue();
            if (selected == null) { error.setText("Choose a member."); return; }
            mutate(() -> store.checkIn(session, selected.id()));
        });
        var table = visitTable(visits);
        table.mount(Ui.row(8, member, checkIn, Ui.space(), table.action("Check out", Glyph.CLOCK, "secondary",
                visit -> mutate(() -> store.checkOut(session, visit.id())))), null);
        append(table);
    }

    private void history(List<Visit> visits) {
        var table = visitTable(visits);
        table.mount(Ui.row(8, Ui.label(visits.stream().filter(v -> v.checkedOut() != null).count() + " completed", "muted"),
                Ui.space(), Ui.button("Export CSV", Glyph.EXPORT, "secondary", () -> {
                    String csv = CsvCodec.write(List.of("Member", "Check-in", "Check-out", "Status"), visits.stream()
                            .map(v -> List.of(v.member(), stamp(v.checkedIn()), stamp(v.checkedOut()),
                                    v.checkedOut() == null ? "Checked in" : "Completed")).toList(), true);
                    shell.saveBinary(app.stage(), "Export attendance",
                            "gymstack-attendance.csv", new FileChooser.ExtensionFilter("CSV files (*.csv)", "*.csv"),
                            () -> csv.getBytes(StandardCharsets.UTF_8));
                })), null);
        append(table);
    }

    private RecordsTable<Visit> visitTable(List<Visit> visits) {
        var table = new RecordsTable<Visit>(visits, "visits", "No visits", "Attendance appears here after check-in.");
        table.columns(Ui.textColumn("MEMBER", 220, Visit::member), Ui.textColumn("CHECK-IN", 155, v -> stamp(v.checkedIn())),
                Ui.textColumn("CHECK-OUT", 155, v -> stamp(v.checkedOut())),
                Ui.textColumn("STATUS", 120, v -> v.checkedOut() == null ? "Checked in" : "Completed"));
        return table;
    }

    private void schedule(List<Slot> slots) {
        boolean trainerView = session.staff().role() == Role.TRAINER;
        var table = new RecordsTable<Slot>(slots, "entries", "No schedule entries",
                trainerView ? "Choose another date range to see your schedule." : "Choose another date range or add availability.");
        table.columns(Ui.textColumn("TRAINER", 185, Slot::trainer), Ui.textColumn("START", 160, s -> stamp(s.starts())),
                Ui.textColumn("END", 160, s -> stamp(s.ends())), Ui.textColumn("AVAILABILITY", 130,
                s -> s.availability() == Availability.AVAILABLE ? "Available" : "Unavailable"));
        if (trainerView) {
            table.mount(Ui.label("Your schedule", "muted"), null);
        } else {
            ComboBox<GymService.Lookup> trainer = Ui.choice(app.service().scheduleTrainers(), "Choose a trainer", GymService.Lookup::name);
            ComboBox<Availability> availability = Ui.choice(List.of(Availability.values()), "Availability",
                    value -> value == Availability.AVAILABLE ? "Available" : "Unavailable");
            availability.setValue(Availability.AVAILABLE);
            DatePicker date = Ui.date(shell.today());
            TextField opens = Ui.field("09:00", "HH:mm");
            TextField closes = Ui.field("10:00", "HH:mm");
            FlowPane editor = new FlowPane(8, 5, field("Trainer", trainer), field("Date", date),
                    field("Start (24-hour)", opens), field("End (24-hour)", closes), field("Availability", availability));
            editor.getChildren().add(Ui.button("Add schedule", Glyph.PLUS, "primary", () -> {
                try {
                    GymService.Lookup selected = require(trainer, "Choose a trainer.");
                    LocalDate selectedDate = Ui.readDate(date);
                    Instant startAt = localTime(selectedDate, opens.getText());
                    Instant endAt = localTime(selectedDate, closes.getText());
                    Availability selectedAvailability = require(availability, "Choose availability.");
                    mutate(() -> store.schedule(session, selected.id(), startAt, endAt, selectedAvailability));
                } catch (GymException failure) { error.setText(failure.getMessage()); }
            }));
            table.mount(new VBox(7, editor, Ui.row(8, Ui.space(), table.action("Remove schedule", null, "secondary",
                    slot -> mutate(() -> store.removeSlot(session, slot.id()))))), null);
        }
        append(table);
    }

    private void renewals() {
        var queue = app.service().renewalQueue();
        ComboBox<Plan> plan = Ui.choice(queue.plans(),
                "Choose renewal plan", p -> p.name() + " · " + Formats.money(p.fee(), p.currencyCode()));
        var table = new RecordsTable<GymService.Renewal>(queue.renewals(), "renewals", "No renewals in the next 30 days",
                "Expired latest terms are also included when eligible.");
        table.columns(Ui.textColumn("MEMBER", 185, GymService.Renewal::member), Ui.textColumn("PLAN", 140, GymService.Renewal::plan),
                Ui.textColumn("EXPIRY", 125, term -> Formats.date(term.end())),
                Ui.textColumn("STATUS", 105, term -> term.status().toString()));
        table.mount(Ui.row(8, plan, Ui.space(), table.action("Renew", Glyph.RENEW, "primary", term -> {
            Plan chosen = plan.getValue();
            if (chosen == null) { error.setText("Choose a renewal plan."); return; }
            mutate(() -> {
                String actor = store.renewalActor(session);
                app.service().renewMembership(term.id(), chosen.id(), actor);
            });
        })), Ui.label("Due within 30 days, including expired latest terms", "muted"));
        append(table);
    }

    private void staff(List<Staff> staff) {
        TextField username = Ui.field("", "Username");
        TextField name = Ui.field("", "Display name");
        PasswordField password = new PasswordField();
        ComboBox<Role> role = Ui.choice(List.of(Role.FRONT_DESK, Role.TRAINER), "Role", Role::toString);
        role.setValue(Role.FRONT_DESK);
        ComboBox<Trainer> trainer = Ui.choice(shell.data().trainers(), "Linked trainer", Trainer::name);
        trainer.disableProperty().bind(role.valueProperty().isNotEqualTo(Role.TRAINER));
        var table = new RecordsTable<Staff>(staff, "accounts", "No staff", "Add a front-desk or trainer account.");
        table.columns(Ui.textColumn("NAME", 180, Staff::name), Ui.textColumn("USERNAME", 130, Staff::username),
                Ui.textColumn("ROLE", 125, account -> account.role().toString()),
                Ui.textColumn("STATUS", 100, account -> account.enabled() ? "Enabled" : "Disabled"));
        FlowPane form = new FlowPane(8, 5, field("Username", username), field("Display name", name),
                field("Password", password), field("Role", role), field("Linked trainer", trainer));
        form.getChildren().add(Ui.button("Add staff account", Glyph.PLUS, "primary", () -> {
            String login = username.getText();
            String display = name.getText();
            Role selected = role.getValue();
            Trainer linked = selected == Role.TRAINER ? trainer.getValue() : null;
            char[] secret = password.getText().toCharArray();
            password.clear();
            mutate(() -> {
                try {
                    store.addStaff(session, login, display, selected, linked == null ? null : linked.id(), secret);
                } finally {
                    Arrays.fill(secret, '\0');
                }
            });
        }));
        table.mount(new VBox(7, form, Ui.row(8, Ui.space(), table.action("Enable / disable", null, "secondary",
                account -> mutate(() -> store.setStaffEnabled(session, account.id(), !account.enabled()))))), null);
        append(table);
    }

    private void audit(List<Audit> audit) {
        var table = new RecordsTable<Audit>(audit, "events", "No operational activity", "Choose a different date range.");
        table.columns(Ui.textColumn("WHEN", 150, entry -> stamp(entry.at())), Ui.textColumn("STAFF", 175, Audit::actor),
                Ui.textColumn("ACTION", 185, Audit::action), Ui.textColumn("SUBJECT", 140, Audit::subject));
        table.mount(Ui.label("Attendance, schedule and staff account changes", "muted"), null);
        append(table);
        shell.data().activity().stream().filter(event -> event.title().equals("Membership renewed"))
                .filter(event -> !event.date().isBefore(from) && !event.date().isAfter(through)).forEach(event ->
                        body.getChildren().add(Ui.wrapped(Formats.date(event.date()) + " · " + event.title() + " — " +
                                event.detail(), "muted")));
    }

    private enum PasswordAction { CHANGE, RECOVER_OWNER, REPLACE_CODE }

    private void ownerRecoveryDialog(boolean regenerate) {
        credentialDialog(regenerate ? PasswordAction.REPLACE_CODE : PasswordAction.RECOVER_OWNER);
    }

    private void showChangePassword() {
        if (session != null && !app.demo()) credentialDialog(PasswordAction.CHANGE);
    }

    private void credentialDialog(PasswordAction action) {
        String heading = switch (action) {
            case CHANGE -> "Change password";
            case RECOVER_OWNER -> "Recover Owner password";
            case REPLACE_CODE -> "Issue an Owner recovery code";
        };
        String description = switch (action) {
            case CHANGE -> "Signed in as " + session.staff().name() + " · " + session.staff().role();
            case RECOVER_OWNER -> "Use the offline Owner password recovery code you saved. The database Recovery Key has a separate purpose.";
            case REPLACE_CODE -> "Confirm your current password. The new code replaces any code already issued.";
        };
        String proofLabel = action == PasswordAction.RECOVER_OWNER ? "Owner password recovery code" : "Current password";
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(heading + " — GymStack");
        PasswordField proof = new PasswordField();
        proof.setId("credential-proof");
        PasswordField password = new PasswordField();
        password.setId("credential-new-password");
        PasswordField confirmation = new PasswordField();
        confirmation.setId("credential-confirm-password");
        Label message = AuthView.feedback();
        VBox fields = new VBox(12, AuthView.heading(heading, description), message, AuthView.field(proofLabel, proof));
        fields.getStyleClass().add("auth-dialog-content");
        if (action != PasswordAction.REPLACE_CODE) {
            fields.getChildren().addAll(AuthView.field("New password", password),
                    Ui.wrapped("Use 12–256 characters.", "auth-description"), AuthView.field("Confirm new password", confirmation));
        }
        AuthView.dialog(app, dialog, fields);
        var pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        var submit = (Button) pane.lookupButton(ButtonType.OK);
        String label = switch (action) {
            case CHANGE -> "Update password";
            case RECOVER_OWNER -> "Reset Owner password";
            case REPLACE_CODE -> "Issue recovery code";
        };
        submit.setText(label);
        submit.getStyleClass().add("primary");
        submit.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            message.setText("");
            String entered = action == PasswordAction.RECOVER_OWNER ? proof.getText().strip() : proof.getText();
            if (entered.isEmpty()) {
                message.setText("Enter " + (action == PasswordAction.RECOVER_OWNER
                        ? "the Owner password recovery code." : "your current password."));
                proof.requestFocus();
                return;
            }
            if (action != PasswordAction.REPLACE_CODE && !validNewPassword(password, confirmation, message)) return;
            char[] authority = entered.toCharArray();
            char[] replacement = password.getText().toCharArray();
            proof.clear();
            password.clear();
            confirmation.clear();
            pane.setDisable(true);
            submit.setText("Working…");
            app.run(() -> {
                try {
                    return switch (action) {
                        case CHANGE -> {
                            store.changePassword(session, authority, replacement);
                            yield null;
                        }
                        case RECOVER_OWNER -> store.recoverOwnerPassword(authority, replacement);
                        case REPLACE_CODE -> store.regenerateOwnerRecoveryCode(session, authority);
                    };
                } finally {
                    Arrays.fill(authority, '\0');
                    Arrays.fill(replacement, '\0');
                }
            }, code -> {
                pane.setDisable(false);
                dialog.close();
                if (action == PasswordAction.CHANGE) {
                    shell.notice("Password updated.", false);
                    refresh();
                } else {
                    if (action == PasswordAction.RECOVER_OWNER) {
                        credentials(false);
                    }
                    showOwnerRecoveryCode(code);
                }
            }, failure -> {
                pane.setDisable(false);
                submit.setText(label);
                message.setText(failure);
                proof.requestFocus();
            });
        });
        proof.setOnAction(event -> { if (action == PasswordAction.REPLACE_CODE) submit.fire(); else password.requestFocus(); });
        password.setOnAction(event -> confirmation.requestFocus());
        confirmation.setOnAction(event -> submit.fire());
        dialog.setOnShown(event -> AuthView.focus(proof));
        dialog.setOnCloseRequest(event -> { if (pane.isDisabled()) event.consume(); });
        dialog.setOnHidden(event -> {
            proof.clear();
            password.clear();
            confirmation.clear();
        });
        dialog.show();
    }

    private void showOwnerRecoveryCode(char[] code) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Owner password recovery code — GymStack");
        TextField value = new TextField(new String(code));
        Arrays.fill(code, '\0');
        value.setEditable(false);
        value.setId("owner-password-recovery-display");
        value.getStyleClass().add("auth-code");
        VBox content = new VBox(14,
                AuthView.heading("Save your recovery code", "This is the only time GymStack displays this code."),
                AuthView.field("Owner password recovery code", value),
                Ui.wrapped("Store it offline or in a password manager. A successful password reset replaces this code.", "auth-description"),
                Ui.wrapped("Keep the database Recovery Key separately. It unlocks encrypted storage.", "preview"));
        content.getStyleClass().add("auth-dialog-content");
        AuthView.dialog(app, dialog, content);
        var pane = dialog.getDialogPane();
        pane.getButtonTypes().add(ButtonType.CLOSE);
        Button done = (Button) pane.lookupButton(ButtonType.CLOSE);
        done.setText("Done");
        done.getStyleClass().add("primary");
        dialog.setOnShown(event -> AuthView.focus(done));
        dialog.setOnHidden(event -> value.clear());
        dialog.show();
    }

    private void append(RecordsTable<?> table) {
        body.getChildren().add(table);
    }

    private <T> void run(Callable<T> action, Consumer<T> loaded) {
        run(action, loaded, error::setText);
    }

    private <T> void run(Callable<T> action, Consumer<T> loaded, Consumer<String> onFailure) {
        error.setText("");
        content.setDisable(true);
        app.run(action, value -> {
            content.setDisable(false);
            if (active) {
                shell.notice("Ready", false);
                loaded.accept(value);
            } else if (value instanceof Session discarded) store.signOut(discarded);
            else if (value instanceof OwnerEnrollment discarded) {
                store.signOut(discarded.session());
                if (discarded.recoveryCode() != null) Arrays.fill(discarded.recoveryCode(), '\0');
            }
        }, message -> {
            content.setDisable(false);
            if (session != null && !app.demo() && !store.isSessionValid(session)) {
                session = null;
                app.lockLive();
                return;
            }
            onFailure.accept(message);
        });
    }

    @FunctionalInterface private interface Mutation { void run() throws Exception; }

    private void mutate(Mutation action) {
        run(() -> { action.run(); return null; }, ignored -> { shell.refresh(); refresh(); });
    }

    private ZoneId zone() { return app.workspaceZone(); }
    private Instant start() { return from.atStartOfDay(zone()).toInstant(); }
    private Instant end() { return through.plusDays(1).atStartOfDay(zone()).toInstant(); }

    private String stamp(Instant time) {
        if (time == null) return "—";
        var localized = time.atZone(zone());
        return Formats.date(localized.toLocalDate()) + " · " + localized.toLocalTime().format(
                java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }

    private Instant localTime(LocalDate date, String text) throws GymException {
        try {
            if (date == null) throw new GymException("Choose a date.");
            LocalDateTime local = date.atTime(LocalTime.parse(text.strip()));
            var offsets = zone().getRules().getValidOffsets(local);
            if (offsets.size() != 1) throw new GymException("Choose a time outside the clock-change interval.");
            return local.toInstant(offsets.getFirst());
        } catch (DateTimeParseException failure) {
            throw new GymException("Enter a time in 24-hour HH:mm format.");
        }
    }

    private static VBox field(String name, Control input) {
        Label label = Ui.label(name, "muted");
        label.setLabelFor(input);
        return new VBox(4, label, input);
    }

    private static <T> T require(ComboBox<T> input, String message) throws GymException {
        if (input.getValue() == null) throw new GymException(message);
        return input.getValue();
    }
}
