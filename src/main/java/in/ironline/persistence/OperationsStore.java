package in.ironline.persistence;

import in.ironline.model.GymException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

public final class OperationsStore {
    public enum Role {
        OWNER("Owner"), FRONT_DESK("Front desk"), TRAINER("Trainer");

        private final String label;
        Role(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    public enum Availability { AVAILABLE, UNAVAILABLE }
    public record Staff(String id, String username, String name, Role role, String trainerId, boolean enabled) {}
    public record Visit(String id, String member, Instant checkedIn, Instant checkedOut) {}
    public record Slot(String id, String trainer, Instant starts, Instant ends, Availability availability) {}
    public record Audit(Instant at, String actor, String action, String subject) {}

    public static final long IDLE_TIMEOUT_MILLIS = 30L * 60_000L;
    public static final long MAX_SESSION_MILLIS = 12L * 3600_000L;

    public static final class Session {
        private final OperationsStore workspace;
        private final Staff staff;
        private final long issuedAt;
        private volatile long lastActiveAt;
        private volatile byte[] credentialSalt;
        private final long credentialVersion;
        private final long generation;
        private final long authEpoch;
        private volatile boolean valid = true;

        private Session(OperationsStore workspace, Staff staff, byte[] credentialSalt, long credentialVersion, long authEpoch, long now) {
            this.workspace = workspace;
            this.staff = staff;
            this.credentialSalt = credentialSalt == null ? new byte[0] : credentialSalt.clone();
            this.credentialVersion = credentialVersion;
            this.generation = workspace.generation;
            this.authEpoch = authEpoch;
            this.issuedAt = now;
            this.lastActiveAt = now;
        }

        public Staff staff() { return staff; }
        public Instant issuedAt() { return Instant.ofEpochMilli(issuedAt); }
        public Instant lastActiveAt() { return Instant.ofEpochMilli(lastActiveAt); }

        private boolean isExpired(long now) {
            return now - lastActiveAt > IDLE_TIMEOUT_MILLIS || now - issuedAt > MAX_SESSION_MILLIS;
        }

        private void touch(long now) {
            if (now > lastActiveAt) lastActiveAt = now;
        }
    }

    private static final int WORK_FACTOR = 600_000;
    public static final long INITIAL_LOCKOUT_MILLIS = 30_000L;
    public static final long ELEVATED_LOCKOUT_MILLIS = 300_000L;
    public static final long MAX_LOCKOUT_MILLIS = 900_000L;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final FileGymStore store;
    private final Clock clock;
    private final String kind;
    private volatile long generation;

    public OperationsStore(FileGymStore store, Clock clock, boolean demo) {
        this.store = Objects.requireNonNull(store);
        this.clock = Objects.requireNonNull(clock);
        this.kind = demo ? "demo" : "live";
    }


    public void initializeDemo(LocalDate day, ZoneId zone) throws IOException, GymException {
        if (!kind.equals("demo")) throw new GymException("Sample accounts are available only in Demo.");
        write(connection -> {
            if (exists(connection, "SELECT 1 FROM operations_staff LIMIT 1")) return null;
            char[] secret = "gymstack-demo-operations".toCharArray();
            try {
                Staff owner = addStaff(connection, "demo.owner", "Demo owner", Role.OWNER, null, secret);
                Staff desk = addStaff(connection, "demo.desk", "Demo front desk", Role.FRONT_DESK, null, secret);
                addStaff(connection, "evening.desk", "Evening front desk", Role.FRONT_DESK, null, secret);
                List<UUID> trainerIds = new ArrayList<>();
                try (var query = command(connection, "SELECT id FROM trainers ORDER BY sort_order LIMIT 4");
                     var rows = query.executeQuery()) {
                    while (rows.next()) trainerIds.add(UUID.fromString(rows.getString(1)));
                }
                if (!trainerIds.isEmpty()) {
                    UUID primary = trainerIds.get(0);
                    addStaff(connection, "demo.trainer", "Demo trainer", Role.TRAINER, primary, secret);
                    String primaryName = entityName(connection, "trainers", primary);
                    execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                            primary, primaryName, demoTime(day, 9, 0, zone), demoTime(day, 11, 0, zone), Availability.AVAILABLE.name());
                    execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                            primary, primaryName, demoTime(day, 14, 0, zone), demoTime(day, 16, 0, zone), Availability.UNAVAILABLE.name());
                }
                if (trainerIds.size() > 2) {
                    UUID third = trainerIds.get(2);
                    String thirdName = entityName(connection, "trainers", third);
                    execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                            third, thirdName, demoTime(day, 10, 0, zone), demoTime(day, 12, 0, zone), Availability.AVAILABLE.name());
                    execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                            third, thirdName, demoTime(day.plusDays(1), 16, 0, zone), demoTime(day.plusDays(1), 18, 0, zone), Availability.AVAILABLE.name());
                }
                if (trainerIds.size() > 3) {
                    UUID fourth = trainerIds.get(3);
                    addStaff(connection, "leena.coach", "Leena Iyer (Coach)", Role.TRAINER, fourth, secret);
                    String fourthName = entityName(connection, "trainers", fourth);
                    execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                            fourth, fourthName, demoTime(day, 15, 0, zone), demoTime(day, 17, 0, zone), Availability.AVAILABLE.name());
                    execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                            fourth, fourthName, demoTime(day.plusDays(1), 8, 0, zone), demoTime(day.plusDays(1), 10, 0, zone), Availability.UNAVAILABLE.name());
                }
                try (var members = command(connection, "SELECT id, name FROM members ORDER BY sort_order LIMIT 8");
                     var rows = members.executeQuery()) {
                    int index = 0;
                    while (rows.next()) {
                        String id = rows.getString(1);
                        String name = rows.getString(2);
                        switch (index++) {
                            case 0 -> insertCompletedVisit(connection, id, name, demoTime(day.minusDays(1), 9, 0, zone), demoTime(day.minusDays(1), 10, 15, zone), desk.id());
                            case 1 -> insertOpenVisit(connection, id, name, demoTime(day, 8, 0, zone), desk.id());
                            case 2 -> insertOpenVisit(connection, id, name, demoTime(day, 8, 25, zone), desk.id());
                            case 3 -> insertCompletedVisit(connection, id, name, demoTime(day.minusDays(2), 17, 30, zone), demoTime(day.minusDays(2), 18, 45, zone), desk.id());
                            case 4 -> insertOpenVisit(connection, id, name, demoTime(day, 9, 10, zone), desk.id());
                            case 5 -> insertCompletedVisit(connection, id, name, demoTime(day.minusDays(3), 7, 15, zone), demoTime(day.minusDays(3), 8, 30, zone), desk.id());
                            case 6 -> insertCompletedVisit(connection, id, name, demoTime(day.minusDays(4), 18, 0, zone), demoTime(day.minusDays(4), 19, 10, zone), desk.id());
                            case 7 -> insertCompletedVisit(connection, id, name, demoTime(day.minusDays(5), 6, 45, zone), demoTime(day.minusDays(5), 7, 55, zone), desk.id());
                        }
                    }
                }
                audit(connection, owner, "Demo operations initialized", "Sample workspace");
                audit(connection, desk, "Morning shift opened", "Front desk · Demo front desk");
                audit(connection, owner, "Trainer schedule published", "Vikram Rao, Aditya Mehta, Leena Iyer");
                audit(connection, desk, "Active floor check-ins synced", "Maya Dutta, Rohan Das, Kabir Saha");
            } finally {
                Arrays.fill(secret, '\0');
            }
            return null;
        });
    }

    private static void insertCompletedVisit(Connection connection, String memberId, String memberName,
                                             long checkedIn, long checkedOut, String staffId) throws SQLException {
        execute(connection, "INSERT INTO operations_visits VALUES (?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), memberId, memberName, checkedIn, checkedOut, staffId, staffId);
    }

    private static void insertOpenVisit(Connection connection, String memberId, String memberName,
                                        long checkedIn, String staffId) throws SQLException {
        execute(connection, """
                INSERT INTO operations_visits(id, member_id, member_name, checked_in, entered_by)
                VALUES (?, ?, ?, ?, ?)
                """, UUID.randomUUID(), memberId, memberName, checkedIn, staffId);
    }

    public Session demoSession(Role role) throws IOException, GymException {
        if (!kind.equals("demo")) throw new GymException("Sample accounts are available only in Demo.");
        return read(connection -> {
            String username = switch (role) {
                case OWNER -> "demo.owner";
                case FRONT_DESK -> "demo.desk";
                case TRAINER -> "demo.trainer";
            };
            try (var query = command(connection, "SELECT * FROM operations_staff WHERE username = ? AND enabled = 1", username);
                 var row = query.executeQuery()) {
                if (!row.next()) throw new GymException("This sample role is unavailable.");
                return new Session(this, staff(row), row.getBytes("salt"), 0L, 0L, clock.millis());
            }
        });
    }

    private static long demoTime(LocalDate date, int hour, int minute, ZoneId zone) {
        return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli();
    }

    public boolean needsOwner() throws IOException, GymException {
        return read(this::needsOwner);
    }

    private boolean needsOwner(Connection connection) throws SQLException, GymException {
        boolean empty = !exists(connection, "SELECT 1 FROM operations_staff LIMIT 1");
        if (kind.equals("demo")) return empty;
        if (empty && !exists(connection, "SELECT 1 FROM metadata WHERE key = 'live_owner_enrolled'")) return true;
        if (countActiveOwners(connection) == 0) {
            throw new GymException("The Live workspace has no active Owner. Restore an authorized backup.");
        }
        return false;
    }

    Session createOwner(String username, String name, char[] password) throws IOException, GymException {
        if (!kind.equals("demo")) throw new GymException("Use Live Owner enrollment.");
        return write(connection -> createOwner(connection, username, name, password));
    }

    public record OwnerEnrollment(Session session, char[] recoveryCode) {}

    public OwnerEnrollment enrollOwner(String username, String name, char[] password) throws IOException, GymException {
        requireLiveRecovery();
        return write(connection -> {
            Session owner = createOwner(connection, username, name, password);
            return new OwnerEnrollment(owner, replaceRecoveryCode(connection));
        });
    }

    private Session createOwner(Connection connection, String username, String name, char[] password)
        throws SQLException, GymException {
        if (!needsOwner(connection)) {
            throw new GymException("An owner account already exists.");
        }
        Staff owner = addStaff(connection, username, name, Role.OWNER, null, password);
        if (!kind.equals("demo")) writeMetaLong(connection, "live_owner_enrolled", 1L);
        audit(connection, owner, "Owner account created", owner.name());
        return new Session(this, owner, staffSalt(connection, owner.id()), 0L, readMetaLong(connection, "auth_session_epoch"), clock.millis());
    }

    public Session signIn(String username, char[] password) throws IOException, GymException {
        synchronized (store) {
            return signInLocked(username, password);
        }
    }

    private Session signInLocked(String username, char[] password) throws IOException, GymException {
        if (!kind.equals("demo") && needsOwner()) throw new GymException("Set up the Live Owner account first.");
        long now = clock.millis();
        long[] state = read(connection -> new long[]{
                readMetaLong(connection, "auth_failed_attempts"),
                readMetaLong(connection, "auth_locked_until")
        });
        int failures = (int) Math.max(0, Math.min(Integer.MAX_VALUE, state[0]));
        long lockedUntil = state[1];
        if (lockedUntil > now + MAX_LOCKOUT_MILLIS) {
            lockedUntil = now + MAX_LOCKOUT_MILLIS;
        }
        if (now < lockedUntil) throw new GymException("Wait before trying to sign in again.");
        if (password == null || password.length > 256) throw new GymException("Incorrect username or password.");
        String key = username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
        record Authenticated(Staff staff, byte[] salt, long version, long epoch) {}
        Authenticated verified = read(connection -> {
            try (var query = command(connection, "SELECT * FROM operations_staff WHERE username = ?", key);
                 var row = query.executeQuery()) {
                boolean present = row.next();
                byte[] salt = present ? row.getBytes("salt") : new byte[16];
                byte[] expected = present ? row.getBytes("password_hash") : new byte[32];
                int iterations = present ? row.getInt("iterations") : WORK_FACTOR;
                boolean matches = MessageDigest.isEqual(expected, hash(password, salt, iterations));
                return present && matches && row.getBoolean("enabled")
                        ? new Authenticated(staff(row), salt, credentialVersion(connection, row.getString("id")),
                                readMetaLong(connection, "auth_session_epoch"))
                        : null;
            }
        });
        if (verified == null) {
            int nextFailures = failures < Integer.MAX_VALUE ? failures + 1 : Integer.MAX_VALUE;
            long cooldown = cooldownMillis(nextFailures);
            long nextLockedUntil = cooldown > 0 ? now + cooldown : 0L;
            write(connection -> {
                writeMetaLong(connection, "auth_failed_attempts", nextFailures);
                writeMetaLong(connection, "auth_locked_until", nextLockedUntil);
                return null;
            });
            throw new GymException("Incorrect username or password.");
        }
        if (failures > 0 || lockedUntil > 0) {
            write(connection -> {
                writeMetaLong(connection, "auth_failed_attempts", 0L);
                writeMetaLong(connection, "auth_locked_until", 0L);
                return null;
            });
        }
        return new Session(this, verified.staff(), verified.salt(), verified.version(), verified.epoch(), now);
    }

    static long cooldownMillis(int failedAttempts) {
        if (failedAttempts < 5) return 0L;
        if (failedAttempts < 10) return INITIAL_LOCKOUT_MILLIS;
        if (failedAttempts < 15) return ELEVATED_LOCKOUT_MILLIS;
        return MAX_LOCKOUT_MILLIS;
    }

    private static long readMetaLong(Connection connection, String key) throws SQLException {
        try (var query = command(connection, "SELECT value FROM metadata WHERE key = ?", key);
             var row = query.executeQuery()) {
            if (!row.next()) return 0L;
            try {
                return Long.parseLong(row.getString(1));
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
    }

    private static void writeMetaLong(Connection connection, String key, long value) throws SQLException {
        execute(connection, """
                INSERT INTO metadata(key, value) VALUES (?, ?)
                ON CONFLICT(key) DO UPDATE SET value = excluded.value
                """, key, Long.toString(value));
    }

    public void signOut(Session session) {
        synchronized (store) {
            if (session != null && session.workspace == this) session.valid = false;
        }
    }

    public List<Staff> staff(Session session) throws IOException, GymException {
        return read(connection -> {
            authorize(connection, session, Role.OWNER);
            try (var query = command(connection, """
                    SELECT * FROM operations_staff s
                    WHERE NOT EXISTS (SELECT 1 FROM metadata m WHERE m.key = 'archived_staff:' || s.id)
                    ORDER BY display_name, username
                    """);
                 var rows = query.executeQuery()) {
                List<Staff> result = new ArrayList<>();
                while (rows.next()) result.add(staff(rows));
                return List.copyOf(result);
            }
        });
    }

    public void addStaff(Session session, String username, String name, Role role, UUID trainer, char[] password)
            throws IOException, GymException {
        if (role == null || role == Role.OWNER) throw new GymException("Choose a staff role.");
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER);
            if (role == Role.TRAINER) entityName(connection, "trainers", trainer);
            if (role != Role.TRAINER && trainer != null) throw new GymException("Only trainer accounts link to a trainer.");
            var added = addStaff(connection, username, name, role, trainer, password);
            audit(connection, actor, "Staff account created", added.name());
            return null;
        });
    }

    public void changePassword(Session session, char[] currentPassword, char[] newPassword)
            throws IOException, GymException {
        validatePassword(newPassword);
        if (currentPassword == null || currentPassword.length == 0 || currentPassword.length > 256) {
            throw new GymException("Enter your current password.");
        }
        synchronized (store) {
            sessionPasswordChanged(session, currentPassword, newPassword);
        }
    }

    private void sessionPasswordChanged(Session session, char[] currentPassword, char[] newPassword)
            throws IOException, GymException {
        session.credentialSalt = write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK, Role.TRAINER);
            try (var query = command(connection,
                    "SELECT salt, password_hash, iterations FROM operations_staff WHERE id = ? AND enabled = 1",
                    actor.id()); var row = query.executeQuery()) {
                if (!row.next()) throw new GymException("You do not have permission for this operation.");
                byte[] salt = row.getBytes("salt");
                byte[] expected = row.getBytes("password_hash");
                int iterations = row.getInt("iterations");
                if (!MessageDigest.isEqual(expected, hash(currentPassword, salt, iterations))) {
                    throw new GymException("Current password is incorrect.");
                }
            }
            byte[] nextSalt = new byte[16];
            RANDOM.nextBytes(nextSalt);
            execute(connection,
                    "UPDATE operations_staff SET salt = ?, password_hash = ?, iterations = ? WHERE id = ?",
                    nextSalt, hash(newPassword, nextSalt, WORK_FACTOR), WORK_FACTOR, actor.id());
            audit(connection, actor, "Password changed", actor.username());
            return nextSalt;
        });
    }

    public void resetStaffPassword(Session ownerSession, String staffId, char[] newPassword)
            throws IOException, GymException {
        validatePassword(newPassword);
        write(connection -> {
            Staff actor = authorize(connection, ownerSession, Role.OWNER);
            try (var select = command(connection, "SELECT * FROM operations_staff WHERE id = ?", staffId);
                 var row = select.executeQuery()) {
                if (!row.next() || Role.OWNER.name().equals(row.getString("role"))
                        || exists(connection, "SELECT 1 FROM metadata WHERE key = ?", "archived_staff:" + staffId)) {
                    throw new GymException("Choose a staff account.");
                }
                Staff target = staff(row);
                byte[] nextSalt = new byte[16];
                RANDOM.nextBytes(nextSalt);
                execute(connection,
                        "UPDATE operations_staff SET salt = ?, password_hash = ?, iterations = ? WHERE id = ?",
                        nextSalt, hash(newPassword, nextSalt, WORK_FACTOR), WORK_FACTOR, target.id());
                writeMetaLong(connection, "auth_failed_attempts", 0L);
                writeMetaLong(connection, "auth_locked_until", 0L);
                audit(connection, actor, "Staff password reset", target.name());
            }
            return null;
        });
    }

    public boolean isSessionValid(Session session) {
        if (session == null || session.workspace != this || session.generation != generation
                || !session.valid || session.isExpired(clock.millis())) return false;
        try {
            return read(connection -> authorize(connection, session, false, Role.values()) != null);
        } catch (IOException | GymException denied) {
            return false;
        }
    }

    public void setStaffEnabled(Session session, String id, boolean enabled) throws IOException, GymException {
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER);
            try (var select = command(connection, "SELECT * FROM operations_staff WHERE id = ?", id);
                 var row = select.executeQuery()) {
                if (!row.next() || exists(connection, "SELECT 1 FROM metadata WHERE key = ?", "archived_staff:" + id)) {
                    throw new GymException("Choose a staff account.");
                }
                if (Role.OWNER.name().equals(row.getString("role"))) {
                    if (!enabled && countActiveOwners(connection) <= 1) {
                        throw new GymException("The active owner account cannot be disabled.");
                    }
                    throw new GymException("Choose a staff account.");
                }
                Staff account = staff(row);
                if (account.enabled() != enabled) {
                    writeMetaLong(connection, "staff_auth_version:" + id, credentialVersion(connection, id) + 1);
                    execute(connection, "UPDATE operations_staff SET enabled = ? WHERE id = ?", enabled ? 1 : 0, id);
                    audit(connection, actor, enabled ? "Staff account enabled" : "Staff account disabled", account.name());
                }
            }
            return null;
        });
    }

    public void checkIn(Session session, UUID member) throws IOException, GymException {
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK);
            String name = entityName(connection, "members", member);
            requireMembershipAccess(connection, member);
            int inserted = execute(connection, """
                    INSERT OR IGNORE INTO operations_visits(id, member_id, member_name, checked_in, entered_by)
                    VALUES (?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), member, name, clock.millis(), actor.id());
            if (inserted == 0) throw new GymException("This member is already checked in.");
            audit(connection, actor, "Member checked in", name);
            return null;
        });
    }

    private void requireMembershipAccess(Connection connection, UUID member) throws SQLException, GymException {
        LocalDate day;
        try (var query = command(connection, "SELECT time_zone_id FROM workspace_settings WHERE id = 1");
             var row = query.executeQuery()) {
            ZoneId zone = row.next() ? ZoneId.of(row.getString(1)) : clock.getZone();
            day = LocalDate.now(clock.withZone(zone));
        }
        boolean frozen = false;
        boolean cancelled = false;
        try (var query = command(connection, """
                SELECT freeze_windows, cancelled_on
                FROM memberships WHERE member_id = ? AND start_date <= ? AND end_date >= ?
                """, member, day.toString(), day.toString());
             var row = query.executeQuery()) {
            while (row.next()) {
                String cancellation = row.getString(2);
                if (cancellation != null && !day.isBefore(LocalDate.parse(cancellation))) {
                    cancelled = true;
                } else if (SqliteDatabase.decodeHolds(row.getString(1)).stream().anyMatch(hold -> hold.includes(day))) {
                    frozen = true;
                } else {
                    return;
                }
            }
        }
        if (frozen) throw new GymException("This subscription is frozen today.");
        if (cancelled) throw new GymException("This subscription was cancelled.");
    }

    public void checkOut(Session session, String visit) throws IOException, GymException {
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK);
            try (var query = command(connection,
                    "SELECT member_name FROM operations_visits WHERE id = ? AND checked_out IS NULL", visit);
                 var row = query.executeQuery()) {
                if (!row.next()) throw new GymException("This visit is already closed or unavailable.");
                String member = row.getString(1);
                execute(connection, """
                        UPDATE operations_visits SET checked_out = max(checked_in, ?), closed_by = ?
                        WHERE id = ? AND checked_out IS NULL
                        """, clock.millis(), actor.id(), visit);
                audit(connection, actor, "Member checked out", member);
            }
            return null;
        });
    }

    public List<Visit> visits(Session session, Instant start, Instant end, boolean openOnly) throws IOException, GymException {
        if (!openOnly) requireRange(start, end);
        return read(connection -> {
            authorize(connection, session, Role.OWNER, Role.FRONT_DESK);
            String sql = "SELECT id, member_name, checked_in, checked_out FROM operations_visits WHERE ";
            try (var query = openOnly
                    ? command(connection, sql + "checked_out IS NULL ORDER BY checked_in DESC")
                    : command(connection, sql + "checked_in >= ? AND checked_in < ? ORDER BY checked_in DESC, id",
                        start.toEpochMilli(), end.toEpochMilli());
                 var rows = query.executeQuery()) {
                List<Visit> result = new ArrayList<>();
                while (rows.next()) {
                    long out = rows.getLong(4);
                    Instant checkedOut = rows.wasNull() ? null : Instant.ofEpochMilli(out);
                    result.add(new Visit(rows.getString(1), rows.getString(2), Instant.ofEpochMilli(rows.getLong(3)),
                            checkedOut));
                }
                return List.copyOf(result);
            }
        });
    }

    public List<Slot> schedule(Session session, Instant start, Instant end) throws IOException, GymException {
        requireRange(start, end);
        return read(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK, Role.TRAINER);
            if (actor.role() == Role.TRAINER
                    && !exists(connection, "SELECT 1 FROM trainers WHERE id = ?", actor.trainerId())) return List.of();
            String sql = """
                    SELECT id, trainer_name, starts_at, ends_at, availability FROM operations_schedule
                    WHERE starts_at < ? AND ends_at > ?
                    """;
            try (var query = actor.role() == Role.TRAINER
                    ? command(connection, sql + " AND trainer_id = ? ORDER BY starts_at", end.toEpochMilli(),
                        start.toEpochMilli(), actor.trainerId())
                    : command(connection, sql + " ORDER BY starts_at, trainer_name", end.toEpochMilli(), start.toEpochMilli());
                 var rows = query.executeQuery()) {
                List<Slot> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(new Slot(rows.getString(1), rows.getString(2), Instant.ofEpochMilli(rows.getLong(3)),
                            Instant.ofEpochMilli(rows.getLong(4)), Availability.valueOf(rows.getString(5))));
                }
                return List.copyOf(result);
            }
        });
    }

    public void schedule(Session session, UUID trainer, Instant start, Instant end, Availability availability)
            throws IOException, GymException {
        requireRange(start, end);
        Objects.requireNonNull(availability);
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK);
            String name = entityName(connection, "trainers", trainer);
            if (exists(connection, """
                    SELECT 1 FROM operations_schedule WHERE trainer_id = ? AND starts_at < ? AND ends_at > ?
                    """, trainer, end.toEpochMilli(), start.toEpochMilli())) {
                throw new GymException("The trainer already has a schedule entry in that period.");
            }
            execute(connection, "INSERT INTO operations_schedule VALUES (?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                    trainer, name, start.toEpochMilli(), end.toEpochMilli(), availability.name());
            audit(connection, actor, "Trainer schedule added", name);
            return null;
        });
    }

    public void removeSlot(Session session, String id) throws IOException, GymException {
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK);
            try (var query = command(connection, "SELECT trainer_name FROM operations_schedule WHERE id = ?", id);
                 var row = query.executeQuery()) {
                if (!row.next()) throw new GymException("The schedule entry is unavailable.");
                String trainer = row.getString(1);
                execute(connection, "DELETE FROM operations_schedule WHERE id = ?", id);
                audit(connection, actor, "Trainer schedule removed", trainer);
            }
            return null;
        });
    }

    public List<Audit> activity(Session session, Instant start, Instant end) throws IOException, GymException {
        requireRange(start, end);
        return read(connection -> {
            authorize(connection, session, Role.OWNER);
            try (var query = command(connection, """
                    SELECT occurred_at, actor, action, subject FROM operations_audit
                    WHERE occurred_at >= ? AND occurred_at < ? ORDER BY seq DESC
                    """, start.toEpochMilli(), end.toEpochMilli()); var rows = query.executeQuery()) {
                List<Audit> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(new Audit(Instant.ofEpochMilli(rows.getLong(1)), rows.getString(2),
                            rows.getString(3), rows.getString(4)));
                }
                return List.copyOf(result);
            }
        });
    }

    public void requireScope(Session session, boolean ownerOnly) throws IOException, GymException {
        if (kind.equals("demo")) return;
        read(connection -> {
            return authorize(connection, session, ownerOnly
                    ? new Role[]{Role.OWNER}
                    : new Role[]{Role.OWNER, Role.FRONT_DESK});
        });
    }

    public void auditIfProtected(Session session, String event, String subject) throws IOException, GymException {
        if (kind.equals("demo")) return;
        write(connection -> {
            Staff actor = authorize(connection, session, Role.OWNER, Role.FRONT_DESK);
            audit(connection, actor, event, subject);
            return null;
        });
    }

    public void requireOwnerAccess(Session session) throws IOException, GymException {
        read(connection -> authorize(connection, session, Role.OWNER));
    }

    public void requireRenewalAccess(Session session) throws IOException, GymException {
        renewalActor(session);
    }

    public String renewalActor(Session session) throws IOException, GymException {
        Staff actor = read(connection -> authorize(connection, session, Role.OWNER, Role.FRONT_DESK));
        return actor.name() + " (" + actor.username() + ")";
    }

    private Staff addStaff(Connection connection, String username, String name, Role role, UUID trainer, char[] password)
            throws SQLException, GymException {
        String key = username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
        String display = name == null ? "" : name.strip();
        if (!key.matches("[a-z0-9][a-z0-9._-]{2,47}") || display.isBlank() || display.length() > 60) {
            throw new GymException("Use a display name and a 3–48 character username with letters, numbers, dots, underscores or hyphens.");
        }
        validatePassword(password);
        if (exists(connection, "SELECT 1 FROM operations_staff WHERE username = ?", key)) {
            throw new GymException("That username is already in use.");
        }
        String id = UUID.randomUUID().toString();
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        execute(connection, """
                INSERT INTO operations_staff(id, username, display_name, role, trainer_id, salt, password_hash, iterations)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, key, display, role.name(), trainer, salt, hash(password, salt, WORK_FACTOR), WORK_FACTOR);
        return new Staff(id, key, display, role, trainer == null ? null : trainer.toString(), true);
    }

    private static void validatePassword(char[] password) throws GymException {
        if (password == null || password.length < 12 || password.length > 256) {
            throw new GymException("Choose a password with 12–256 characters.");
        }
    }

    private Staff authorize(Connection connection, Session session, Role... allowed) throws SQLException, GymException {
        return authorize(connection, session, true, allowed);
    }

    private Staff authorize(Connection connection, Session session, boolean touch, Role... allowed)
            throws SQLException, GymException {
        if (session != null && session.workspace == this && session.generation == generation && session.valid) {
            long now = clock.millis();
            if (session.isExpired(now)) {
                session.valid = false;
                throw new GymException("Your session has expired. Sign in again.");
            }
            try (var query = command(connection, "SELECT * FROM operations_staff WHERE id = ? AND enabled = 1",
                    session.staff.id()); var row = query.executeQuery()) {
                if (row.next()) {
                    if (!Arrays.equals(session.credentialSalt, row.getBytes("salt"))
                            || session.credentialVersion != credentialVersion(connection, session.staff.id())
                            || session.authEpoch != readMetaLong(connection, "auth_session_epoch")) {
                        session.valid = false;
                        throw new GymException("Your session is no longer valid. Sign in again.");
                    }
                    Staff account = staff(row);
                    if (List.of(allowed).contains(account.role())) {
                        if (touch) session.touch(now);
                        return account;
                    }
                }
            }
        }
        throw new GymException("You do not have permission for this operation.");
    }

    private static long credentialVersion(Connection connection, String id) throws SQLException {
        return readMetaLong(connection, "staff_auth_version:" + id);
    }

    public void markExistingOwnerEnrollment() throws IOException, GymException {
        if (kind.equals("demo")) return;
        write(connection -> {
            if (!needsOwner(connection) && !exists(connection, "SELECT 1 FROM metadata WHERE key = 'live_owner_enrolled'")) {
                writeMetaLong(connection, "live_owner_enrolled", 1L);
            }
            return null;
        });
    }

    private static final String OWNER_RECOVERY = "owner_password_recovery";
    private static final String RECOVERY_FAILURES = "owner_recovery_failures";
    private static final String RECOVERY_LOCKOUT = "owner_recovery_locked_until";

    public char[] regenerateOwnerRecoveryCode(Session session, char[] password) throws IOException, GymException {
        requireLiveRecovery();
        String username = read(connection -> authorize(connection, session, Role.OWNER).username());
        Session reauthenticated = signIn(username, password);
        try {
            return write(connection -> {
                Staff owner = authorize(connection, session, Role.OWNER);
                Staff confirmed = authorize(connection, reauthenticated, Role.OWNER);
                if (!owner.id().equals(confirmed.id())) throw new GymException("Sign in as the current Owner.");
                char[] code = replaceRecoveryCode(connection);
                audit(connection, owner, "Owner password recovery code replaced", owner.username());
                return code;
            });
        } finally {
            signOut(reauthenticated);
        }
    }

    public char[] recoverOwnerPassword(char[] code, char[] newPassword) throws IOException, GymException {
        requireLiveRecovery();
        validatePassword(newPassword);
        synchronized (store) {
            return recoverOwnerPasswordLocked(code, newPassword);
        }
    }

    private char[] recoverOwnerPasswordLocked(char[] code, char[] newPassword) throws IOException, GymException {
        char[] replacement = write(connection -> {
            long now = clock.millis();
            long expires = Math.min(readMetaLong(connection, RECOVERY_LOCKOUT), now + MAX_LOCKOUT_MILLIS);
            if (now < expires) throw new GymException("Wait before trying Owner password recovery again.");
            if (!recoveryCodeMatches(connection, code) || countActiveOwners(connection) != 1) {
                int failures = (int) Math.min(Integer.MAX_VALUE, Math.max(0, readMetaLong(connection, RECOVERY_FAILURES)) + 1);
                writeMetaLong(connection, RECOVERY_FAILURES, failures);
                long cooldown = cooldownMillis(failures);
                writeMetaLong(connection, RECOVERY_LOCKOUT, cooldown == 0 ? 0 : now + cooldown);
                return null;
            }
            Staff owner;
            try (var lookup = command(connection, "SELECT * FROM operations_staff WHERE role = 'OWNER' AND enabled = 1");
                 var row = lookup.executeQuery()) {
                if (!row.next()) throw new GymException("Owner password recovery is unavailable.");
                owner = staff(row);
            }
            byte[] salt = new byte[16];
            RANDOM.nextBytes(salt);
            execute(connection, "UPDATE operations_staff SET salt = ?, password_hash = ?, iterations = ? WHERE id = ?",
                    salt, hash(newPassword, salt, WORK_FACTOR), WORK_FACTOR, owner.id());
            writeMetaLong(connection, "staff_auth_version:" + owner.id(), credentialVersion(connection, owner.id()) + 1);
            writeMetaLong(connection, "auth_failed_attempts", 0L);
            writeMetaLong(connection, "auth_locked_until", 0L);
            writeMetaLong(connection, "auth_session_epoch", readMetaLong(connection, "auth_session_epoch") + 1);
            char[] next = replaceRecoveryCode(connection);
            audit(connection, owner, "Owner password recovered", owner.username());
            return next;
        });
        if (replacement == null) throw new GymException("Owner password recovery failed.");
        generation++;
        return replacement;
    }

    private void requireLiveRecovery() throws GymException {
        if (kind.equals("demo")) throw new GymException("Owner password recovery is available only in Live.");
        if (!store.isKeyUnlocked()) throw new GymException("Unlock Live storage before using Owner password recovery.");
    }

    private static char[] replaceRecoveryCode(Connection connection) throws SQLException {
        byte[] random = new byte[32];
        byte[] salt = new byte[16];
        RANDOM.nextBytes(random);
        RANDOM.nextBytes(salt);
        byte[] encoded = java.util.Base64.getUrlEncoder().withoutPadding().encode(random);
        char[] code = new char[encoded.length];
        for (int i = 0; i < encoded.length; i++) code[i] = (char) encoded[i];
        try {
            var encoder = java.util.Base64.getEncoder();
            String verifier = encoder.encodeToString(salt) + ":" + encoder.encodeToString(hash(code, salt, WORK_FACTOR));
            execute(connection, """
                    INSERT INTO metadata(key, value) VALUES (?, ?)
                    ON CONFLICT(key) DO UPDATE SET value = excluded.value
                    """, OWNER_RECOVERY, verifier);
            writeMetaLong(connection, RECOVERY_FAILURES, 0L);
            writeMetaLong(connection, RECOVERY_LOCKOUT, 0L);
            return code;
        } catch (SQLException | RuntimeException failure) {
            Arrays.fill(code, '\0');
            throw failure;
        } finally {
            Arrays.fill(random, (byte) 0);
            Arrays.fill(encoded, (byte) 0);
        }
    }

    private static boolean recoveryCodeMatches(Connection connection, char[] code) throws SQLException {
        try (var lookup = command(connection, "SELECT value FROM metadata WHERE key = ?", OWNER_RECOVERY);
             var row = lookup.executeQuery()) {
            if (!row.next() || code == null || code.length != 43) return false;
            String[] verifier = row.getString(1).split(":", -1);
            if (verifier.length != 2) return false;
            try {
                var decoder = java.util.Base64.getDecoder();
                byte[] salt = decoder.decode(verifier[0]);
                byte[] expected = decoder.decode(verifier[1]);
                return salt.length == 16 && expected.length == 32
                        && MessageDigest.isEqual(expected, hash(code, salt, WORK_FACTOR));
            } catch (IllegalArgumentException corrupt) {
                return false;
            }
        }
    }

    public record RecoveredWorkspace(Path directory, char[] databaseRecoveryKey) {}

    public static RecoveredWorkspace recoverLiveCopy(Path parent, Path source, Path sourceEnvelope, char[] backupCredential,
                                                     char[] workspacePassphrase, String username, char[] ownerPassword,
                                                     boolean allowLegacy) throws IOException, GymException {
        Path destination = Files.createTempDirectory(parent, "GymStack-Recovered-");
        var recovered = new FileGymStore(destination, false);
        char[] key = null;
        boolean completed = false;
        try {
            key = recovered.setupLiveWithPassphrase(workspacePassphrase);
            var recoveryOperations = new OperationsStore(recovered, Clock.systemUTC(), false);
            recovered.restoreBackup(source, backupCredential, sourceEnvelope,
                    (staged, dek) -> recoveryOperations.verifyRecoveredOwner(staged, dek, username, ownerPassword, allowLegacy));
            Files.writeString(destination.resolve("workspace.txt"), "live");
            completed = true;
            return new RecoveredWorkspace(destination, key);
        } finally {
            recovered.lockWorkspaceKey();
            if (!completed) {
                if (key != null) Arrays.fill(key, '\0');
                try (var files = Files.walk(destination)) {
                    for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
                }
            }
        }
    }

    private void verifyRecoveredOwner(Path staged, byte[] key, String username, char[] password, boolean allowLegacy)
            throws IOException {
        try (var connection = SqliteDatabase.open(staged, false, key)) {
            boolean enrolled = exists(connection, "SELECT 1 FROM metadata WHERE key = 'live_owner_enrolled'");
            boolean hasStaff = exists(connection, "SELECT 1 FROM operations_staff LIMIT 1");
            if (!enrolled && !hasStaff && allowLegacy) return;
            try (var query = command(connection, """
                    SELECT * FROM operations_staff WHERE username = ? AND role = 'OWNER' AND enabled = 1
                    """, username.strip().toLowerCase(Locale.ROOT)); var row = query.executeQuery()) {
                if (password == null || password.length > 256 || !row.next()
                        || !MessageDigest.isEqual(row.getBytes("password_hash"),
                        hash(password, row.getBytes("salt"), row.getInt("iterations")))) {
                    throw new IOException("A valid Owner account from the backup is required to recover this copy.");
                }
                Staff owner = staff(row);
                connection.setAutoCommit(false);
                writeMetaLong(connection, "live_owner_enrolled", 1);
                audit(connection, owner, "Backup recovered to a new workspace", "Live workspace");
                connection.commit();
            }
        } catch (SQLException failure) {
            throw new IOException("Could not verify the recovered workspace's Owner.", failure);
        }
    }

    public FileGymStore.WorkspaceState restoreLiveBackup(Session session, Path source, char[] credential)
            throws IOException, GymException {
        if (kind.equals("demo")) throw new GymException("Select a Live workspace.");
        synchronized (store) {
            Staff owner = read(connection -> authorize(connection, session, Role.OWNER));
            var restored = store.restoreBackup(source, credential,
                    (staged, key) -> preserveRestoreSecurity(staged, key, owner));
            generation++;
            signOut(session);
            return restored;
        }
    }

    private void preserveRestoreSecurity(Path staged, byte[] key, Staff owner) throws IOException {
        try (var current = store.openDatabase(true); var target = SqliteDatabase.open(staged, false, key)) {
            target.setAutoCommit(false);
            try {
                execute(target, "DELETE FROM metadata WHERE key IN (?, ?, ?, 'auth_failed_attempts', 'auth_locked_until', 'live_owner_enrolled', 'auth_session_epoch') OR key GLOB 'staff_auth_version:*' OR key GLOB 'archived_staff:*'",
                        OWNER_RECOVERY, RECOVERY_FAILURES, RECOVERY_LOCKOUT);
                try (var select = current.createStatement(); var rows = select.executeQuery("""
                        SELECT key, value FROM metadata
                        WHERE key IN ('owner_password_recovery', 'owner_recovery_failures', 'owner_recovery_locked_until',
                                      'auth_failed_attempts', 'auth_locked_until', 'live_owner_enrolled')
                           OR key GLOB 'staff_auth_version:*' OR key GLOB 'archived_staff:*'
                        """)) {
                    while (rows.next()) execute(target, "INSERT INTO metadata(key, value) VALUES (?, ?)",
                            rows.getString(1), rows.getString(2));
                }
                // Preserve visit foreign keys without allowing a backup-only identity to authenticate.
                try (var select = target.createStatement();
                     var rows = select.executeQuery("SELECT id FROM operations_staff")) {
                    var ids = new ArrayList<String>();
                    while (rows.next()) ids.add(rows.getString(1));
                    for (String id : ids) {
                        execute(target, "UPDATE operations_staff SET username = ?, enabled = 0, salt = randomblob(16), password_hash = randomblob(32) WHERE id = ?",
                                "~archived-" + id, id);
                        writeMetaLong(target, "archived_staff:" + id, 1);
                    }
                }
                try (var select = current.createStatement(); var rows = select.executeQuery("SELECT * FROM operations_staff")) {
                    while (rows.next()) {
                        String id = rows.getString("id");
                        if (!exists(current, "SELECT 1 FROM metadata WHERE key = ?", "archived_staff:" + id)) {
                            execute(target, "DELETE FROM metadata WHERE key = ?", "archived_staff:" + id);
                        }
                        execute(target, """
                                INSERT INTO operations_staff(id, username, display_name, role, trainer_id, salt, password_hash, iterations, enabled)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                                ON CONFLICT(id) DO UPDATE SET username=excluded.username, display_name=excluded.display_name,
                                  role=excluded.role, trainer_id=excluded.trainer_id, salt=excluded.salt,
                                  password_hash=excluded.password_hash, iterations=excluded.iterations, enabled=excluded.enabled
                                """, id, rows.getString("username"), rows.getString("display_name"), rows.getString("role"),
                                rows.getString("trainer_id"), rows.getBytes("salt"), rows.getBytes("password_hash"),
                                rows.getInt("iterations"), rows.getInt("enabled"));
                    }
                }
                execute(target, "DELETE FROM operations_audit");
                try (var select = current.createStatement();
                     var rows = select.executeQuery("SELECT seq, occurred_at, actor, action, subject FROM operations_audit")) {
                    while (rows.next()) execute(target, "INSERT INTO operations_audit(seq, occurred_at, actor, action, subject) VALUES (?, ?, ?, ?, ?)",
                            rows.getLong(1), rows.getLong(2), rows.getString(3), rows.getString(4), rows.getString(5));
                }
                writeMetaLong(target, "live_owner_enrolled", 1);
                writeMetaLong(target, "auth_session_epoch", readMetaLong(current, "auth_session_epoch") + 1);
                audit(target, owner, "Backup restored", "Live workspace");
                target.commit();
            } catch (SQLException | RuntimeException failure) {
                SqliteDatabase.rollbackQuietly(target);
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("Could not preserve Live credentials and audit history. The restore was stopped.", failure);
        }
    }

    private static byte[] staffSalt(Connection connection, String id) throws SQLException {
        try (var query = command(connection, "SELECT salt FROM operations_staff WHERE id = ?", id);
             var row = query.executeQuery()) {
            return row.next() ? row.getBytes(1) : new byte[0];
        }
    }

    private static Staff staff(ResultSet row) throws SQLException {
        return new Staff(row.getString("id"), row.getString("username"), row.getString("display_name"),
                Role.valueOf(row.getString("role")), row.getString("trainer_id"), row.getBoolean("enabled"));
    }

    private void audit(Connection connection, Staff actor, String event, String subject) throws SQLException {
        execute(connection, "INSERT INTO operations_audit(occurred_at, actor, action, subject) VALUES (?, ?, ?, ?)",
                clock.millis(), actor.name() + " (" + actor.username() + ")", event, subject);
        execute(connection, """
                INSERT INTO metadata(key, value) VALUES ('operations_revision', ?)
                ON CONFLICT(key) DO UPDATE SET value = excluded.value
                """, UUID.randomUUID());
    }

    private static String entityName(Connection connection, String table, UUID id) throws SQLException, GymException {
        String sql = switch (table) {
            case "members" -> "SELECT name FROM members WHERE id = ?";
            case "trainers" -> "SELECT name FROM trainers WHERE id = ?";
            default -> throw new IllegalArgumentException(table);
        };
        try (var query = command(connection, sql, id); var row = query.executeQuery()) {
            if (row.next()) return row.getString(1);
        }
        throw new GymException("Select a record from this workspace.");
    }

    private static void requireRange(Instant start, Instant end) throws GymException {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new GymException("The end must be later than the start.");
        }
    }

    private static byte[] hash(char[] password, byte[] salt, int iterations) {
        var specification = new PBEKeySpec(password, salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).getEncoded();
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Password verification is unavailable.", failure);
        } finally {
            specification.clearPassword();
        }
    }

    @FunctionalInterface
    private interface Query<T> { T run(Connection connection) throws SQLException, GymException; }

    private <T> T read(Query<T> query) throws IOException, GymException { return within(true, query); }
    private <T> T write(Query<T> query) throws IOException, GymException { return within(false, query); }

    private <T> T within(boolean readOnly, Query<T> query) throws IOException, GymException {
        synchronized (store) {
            var file = store.databaseFile();
            if (!Files.isRegularFile(file)) throw new IOException("The workspace database is unavailable.");
            try (Connection connection = store.openDatabase(readOnly)) {
                if (!exists(connection, "SELECT 1 FROM metadata WHERE key = 'workspace_kind' AND value = ?", kind)) {
                    throw new IOException("The selected workspace database does not match.");
                }
                if (readOnly) return query.run(connection);
                connection.setAutoCommit(false);
                try {
                    T result = query.run(connection);
                    connection.commit();
                    return result;
                } catch (SQLException | GymException | RuntimeException failure) {
                    SqliteDatabase.rollbackQuietly(connection);
                    throw failure;
                }
            } catch (SQLException failure) {
                throw new IOException("Could not read or update operations data.", failure);
            }
        }
    }

    private static int countActiveOwners(Connection connection) throws SQLException {
        try (var query = command(connection, "SELECT COUNT(*) FROM operations_staff WHERE role = ? AND enabled = 1",
                Role.OWNER.name());
             var rows = query.executeQuery()) {
            return rows.next() ? rows.getInt(1) : 0;
        }
    }

    private static boolean exists(Connection connection, String sql, Object... values) throws SQLException {
        try (var query = command(connection, sql, values); var rows = query.executeQuery()) {
            return rows.next();
        }
    }

    private static int execute(Connection connection, String sql, Object... values) throws SQLException {
        try (var query = command(connection, sql, values)) { return query.executeUpdate(); }
    }

    private static PreparedStatement command(Connection connection, String sql, Object... values) throws SQLException {
        var query = connection.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) {
            Object value = values[i];
            query.setObject(i + 1, value instanceof UUID ? value.toString() : value);
        }
        return query;
    }
}
