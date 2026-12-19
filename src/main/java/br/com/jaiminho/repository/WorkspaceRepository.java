package br.com.jaiminho.repository;

import br.com.jaiminho.model.RequestDraft;
import br.com.jaiminho.model.Environment;
import br.com.jaiminho.model.WorkspaceCatalog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static br.com.jaiminho.model.WorkspaceCatalog.*;

public final class WorkspaceRepository {
    private static final String FOLDER_TREE = """
            WITH RECURSIVE subtree(id) AS (
                SELECT id FROM folders WHERE id = ?
                UNION ALL
                SELECT f.id FROM folders f JOIN subtree s ON f.parent_id = s.id
            )
            """;
    private final String url;

    public WorkspaceRepository(Path file) throws IOException, SQLException {
        Path database = file.toAbsolutePath();
        Files.createDirectories(database.getParent());
        url = "jdbc:sqlite:" + database;
        initialize();
    }

    public WorkspaceCatalog catalog() throws SQLException {
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            WorkspaceCatalog catalog = new WorkspaceCatalog(
                    read(connection, "SELECT id, name FROM collections ORDER BY id",
                            row -> new Collection(row.getLong("id"), row.getString("name"))),
                    read(connection, "SELECT id, collection_id, parent_id, name FROM folders ORDER BY id",
                            row -> new Folder(row.getLong("id"), location(row, "parent_id"), row.getString("name"))),
                    read(connection, "SELECT id, collection_id, folder_id, name, method FROM requests ORDER BY id",
                            WorkspaceRepository::summary));
            connection.commit();
            return catalog;
        }
    }

    public Environments environments() throws SQLException {
        try (var connection = connect(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            List<Environment> environments = new ArrayList<>();
            try (var row = statement.executeQuery("""
                    SELECT e.id, e.name, v.name AS variable, v.value
                    FROM environments e LEFT JOIN environment_variables v ON v.environment_id = e.id
                    ORDER BY e.id, v.position
                    """)) {
                long id = 0;
                String name = null;
                Map<String, String> variables = new LinkedHashMap<>();
                while (row.next()) {
                    long currentId = row.getLong("id");
                    if (currentId != id) {
                        if (id != 0) {
                            environments.add(new Environment(id, name, variables));
                        }
                        id = currentId;
                        name = row.getString("name");
                        variables.clear();
                    }
                    String key = row.getString("variable");
                    if (key != null) {
                        variables.put(key, row.getString("value"));
                    }
                }
                if (id != 0) {
                    environments.add(new Environment(id, name, variables));
                }
            }
            long active = 0;
            try (var row = statement.executeQuery("SELECT environment_id FROM environment_selection WHERE id = 1")) {
                if (row.next()) {
                    active = row.getLong(1);
                }
            }
            connection.commit();
            return new Environments(environments, active);
        }
    }

    public Environment saveEnvironment(long id, String name, Map<String, String> variables) throws SQLException {
        String cleanName = requiredName(name);
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            try {
                String sql = id == 0 ? "INSERT INTO environments (name) VALUES (?) RETURNING id"
                        : "UPDATE environments SET name = ? WHERE id = ? RETURNING id";
                long saved;
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, cleanName);
                    if (id != 0) {
                        statement.setLong(2, id);
                    }
                    saved = insertId(statement);
                }
                try (var statement = connection.prepareStatement("DELETE FROM environment_variables WHERE environment_id = ?")) {
                    statement.setLong(1, saved);
                    statement.executeUpdate();
                }
                try (var statement = connection.prepareStatement("""
                        INSERT INTO environment_variables (environment_id, position, name, value) VALUES (?, ?, ?, ?)
                        """)) {
                    int position = 0;
                    for (var variable : variables.entrySet()) {
                        statement.setLong(1, saved);
                        statement.setInt(2, position++);
                        statement.setString(3, variable.getKey());
                        statement.setString(4, variable.getValue());
                        statement.addBatch();
                    }
                    statement.executeBatch();
                }
                connection.commit();
                return new Environment(saved, cleanName, variables);
            } catch (SQLException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    public void selectEnvironment(long id) throws SQLException {
        try (var connection = connect(); var statement = connection.prepareStatement("""
                INSERT INTO environment_selection (id, environment_id) VALUES (1, ?)
                ON CONFLICT(id) DO UPDATE SET environment_id = excluded.environment_id
                """)) {
            if (id == 0) {
                statement.setNull(1, Types.INTEGER);
            } else {
                statement.setLong(1, id);
            }
            statement.executeUpdate();
        }
    }

    public Collection createCollection(String name) throws SQLException {
        String cleanName = requiredName(name);
        try (var connection = connect();
             var statement = connection.prepareStatement("INSERT INTO collections (name) VALUES (?) RETURNING id")) {
            statement.setString(1, cleanName);
            return new Collection(insertId(statement), cleanName);
        }
    }

    public Folder createFolder(String name, Location parent) throws SQLException {
        String cleanName = requiredName(name);
        try (var connection = connect(); var statement = connection.prepareStatement("""
                INSERT INTO folders (name, collection_id, parent_id) VALUES (?, ?, ?) RETURNING id
                """)) {
            statement.setString(1, cleanName);
            setLocation(statement, 2, parent);
            return new Folder(insertId(statement), parent, cleanName);
        }
    }

    public String rename(Item item, String name) throws SQLException {
        String cleanName = requiredName(name);
        String sql = "UPDATE " + item.kind().table + " SET name = ? WHERE id = ?";
        try (var connection = connect(); var statement = connection.prepareStatement(sql)) {
            statement.setString(1, cleanName);
            statement.setLong(2, item.id());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("O item não foi encontrado.");
            }
        }
        return cleanName;
    }

    public Deletion planDeletion(Item item) throws SQLException {
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            Deletion plan = planDeletion(connection, item);
            connection.commit();
            return plan;
        }
    }

    public void delete(Deletion confirmed) throws SQLException {
        try (var connection = connect(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute("PRAGMA defer_foreign_keys = ON");
            try {
                if (!confirmed.equals(planDeletion(connection, confirmed.item()))) {
                    throw new SQLException("O conteúdo do item mudou desde a confirmação.");
                }
                deleteIds(connection, Kind.REQUEST, confirmed.requests());
                deleteIds(connection, Kind.FOLDER, confirmed.folders());
                if (confirmed.item().kind() == Kind.COLLECTION) {
                    deleteIds(connection, Kind.COLLECTION, Set.of(confirmed.item().id()));
                }
                connection.commit();
            } catch (SQLException error) {
                rollback(connection, error);
                throw error;
            }
        }
    }

    private static Deletion planDeletion(Connection connection, Item item) throws SQLException {
        String name;
        try (var statement = connection.prepareStatement("SELECT name FROM " + item.kind().table + " WHERE id = ?")) {
            statement.setLong(1, item.id());
            try (var row = statement.executeQuery()) {
                if (!row.next()) {
                    throw new SQLException("O item não foi encontrado.");
                }
                name = row.getString("name");
            }
        }
        return switch (item.kind()) {
            case COLLECTION -> new Deletion(item, name,
                    matchingIds(connection, "SELECT id FROM folders WHERE collection_id = ?", item.id()),
                    matchingIds(connection, "SELECT id FROM requests WHERE collection_id = ?", item.id()));
            case FOLDER -> new Deletion(item, name,
                    matchingIds(connection, FOLDER_TREE + "SELECT id FROM subtree", item.id()),
                    matchingIds(connection, FOLDER_TREE + "SELECT id FROM requests WHERE folder_id IN (SELECT id FROM subtree)", item.id()));
            case REQUEST -> new Deletion(item, name, Set.of(), Set.of(item.id()));
        };
    }

    private static Set<Long> matchingIds(Connection connection, String sql, long id) throws SQLException {
        Set<Long> ids = new HashSet<>();
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    ids.add(rows.getLong(1));
                }
            }
        }
        return Set.copyOf(ids);
    }

    private static void deleteIds(Connection connection, Kind kind, Set<Long> ids) throws SQLException {
        try (var statement = connection.prepareStatement("DELETE FROM " + kind.table + " WHERE id = ?")) {
            for (long id : ids) {
                statement.setLong(1, id);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public RequestSummary save(RequestDraft draft, String name, Location destination) throws SQLException {
        String cleanName = requiredName(name);
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            try {
                long id = saveRequest(connection, draft, cleanName, destination);
                try (var delete = connection.prepareStatement("DELETE FROM request_fields WHERE request_id = ?")) {
                    delete.setLong(1, id);
                    delete.executeUpdate();
                }
                try (var insert = connection.prepareStatement("""
                        INSERT INTO request_fields (request_id, kind, position, enabled, name, value, description)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    addFields(insert, id, "parameter", draft.parameters());
                    addFields(insert, id, "header", draft.headers());
                    insert.executeBatch();
                }
                connection.commit();
                return new RequestSummary(id, destination, cleanName, draft.method());
            } catch (SQLException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    private static void rollback(Connection connection, SQLException error) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            error.addSuppressed(rollbackFailure);
        }
    }

    public RequestDraft load(long id) throws SQLException {
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            RequestDraft draft;
            try (var statement = connection.prepareStatement("SELECT * FROM requests WHERE id = ?")) {
                statement.setLong(1, id);
                try (var row = statement.executeQuery()) {
                    if (!row.next()) {
                        throw new SQLException("Requisição não encontrada.");
                    }
                    RequestSummary saved = summary(row);
                    draft = new RequestDraft(saved.name(), saved.method(), row.getString("url"));
                    draft.markSaved(saved);
                    draft.setAuthType(row.getString("auth_type"));
                    draft.setToken(row.getString("token"));
                    draft.setBody(row.getString("body"));
                }
            }
            try (var statement = connection.prepareStatement("""
                    SELECT * FROM request_fields WHERE request_id = ? ORDER BY kind, position
                    """)) {
                statement.setLong(1, id);
                try (var row = statement.executeQuery()) {
                    while (row.next()) {
                        var fields = row.getString("kind").equals("parameter") ? draft.parameters() : draft.headers();
                        fields.add(new RequestDraft.Field(row.getBoolean("enabled"), row.getString("name"),
                                row.getString("value"), row.getString("description")));
                    }
                }
            }
            connection.commit();
            return draft;
        }
    }

    private void initialize() throws SQLException {
        try (var connection = connect(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS collections (
                        id INTEGER PRIMARY KEY,
                        name TEXT NOT NULL CHECK (length(trim(name)) > 0)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS folders (
                        id INTEGER PRIMARY KEY,
                        collection_id INTEGER NOT NULL REFERENCES collections(id),
                        parent_id INTEGER,
                        name TEXT NOT NULL CHECK (length(trim(name)) > 0),
                        UNIQUE (collection_id, id),
                        FOREIGN KEY (collection_id, parent_id) REFERENCES folders(collection_id, id)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS requests (
                        id INTEGER PRIMARY KEY,
                        collection_id INTEGER NOT NULL REFERENCES collections(id),
                        folder_id INTEGER,
                        name TEXT NOT NULL CHECK (length(trim(name)) > 0),
                        method TEXT NOT NULL,
                        url TEXT NOT NULL,
                        auth_type TEXT NOT NULL,
                        token TEXT NOT NULL,
                        body TEXT NOT NULL,
                        FOREIGN KEY (collection_id, folder_id) REFERENCES folders(collection_id, id)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS request_fields (
                        request_id INTEGER NOT NULL REFERENCES requests(id) ON DELETE CASCADE,
                        kind TEXT NOT NULL CHECK (kind IN ('parameter', 'header')),
                        position INTEGER NOT NULL,
                        enabled INTEGER NOT NULL CHECK (enabled IN (0, 1)),
                        name TEXT NOT NULL,
                        value TEXT NOT NULL,
                        description TEXT NOT NULL,
                        PRIMARY KEY (request_id, kind, position)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS environments (
                        id INTEGER PRIMARY KEY,
                        name TEXT NOT NULL CHECK (length(trim(name)) > 0)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS environment_variables (
                        environment_id INTEGER NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
                        position INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        value TEXT NOT NULL,
                        PRIMARY KEY (environment_id, name)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS environment_selection (
                        id INTEGER PRIMARY KEY CHECK (id = 1),
                        environment_id INTEGER REFERENCES environments(id) ON DELETE SET NULL
                    )
                    """);
            connection.commit();
        }
    }

    private Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 3000");
        } catch (SQLException error) {
            connection.close();
            throw error;
        }
        return connection;
    }

    private static long saveRequest(Connection connection, RequestDraft draft, String name, Location destination)
            throws SQLException {
        var saved = draft.saved();
        String sql = saved == null ? """
                INSERT INTO requests (name, collection_id, folder_id, method, url, auth_type, token, body)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """ : """
                UPDATE requests SET name = ?, collection_id = ?, folder_id = ?, method = ?, url = ?,
                auth_type = ?, token = ?, body = ? WHERE id = ? RETURNING id
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            setLocation(statement, 2, destination);
            statement.setString(4, draft.method());
            statement.setString(5, draft.url());
            statement.setString(6, draft.authType());
            statement.setString(7, draft.token());
            statement.setString(8, draft.body());
            if (saved != null) {
                statement.setLong(9, saved.id());
            }
            return insertId(statement);
        }
    }

    private static void addFields(PreparedStatement statement, long id, String kind, List<RequestDraft.Field> fields)
            throws SQLException {
        for (int position = 0; position < fields.size(); position++) {
            RequestDraft.Field field = fields.get(position);
            statement.setLong(1, id);
            statement.setString(2, kind);
            statement.setInt(3, position);
            statement.setBoolean(4, field.enabled());
            statement.setString(5, field.key());
            statement.setString(6, field.value());
            statement.setString(7, field.description());
            statement.addBatch();
        }
    }

    private static long insertId(PreparedStatement statement) throws SQLException {
        try (var row = statement.executeQuery()) {
            if (!row.next()) {
                throw new SQLException("O registro não foi gravado.");
            }
            return row.getLong(1);
        }
    }

    private static void setLocation(PreparedStatement statement, int index, Location location) throws SQLException {
        statement.setLong(index, location.collectionId());
        if (location.folderId() == null) {
            statement.setNull(index + 1, Types.INTEGER);
        } else {
            statement.setLong(index + 1, location.folderId());
        }
    }

    private static Location location(ResultSet row, String folderColumn) throws SQLException {
        long folder = row.getLong(folderColumn);
        Long folderId = row.wasNull() ? null : folder;
        return new Location(row.getLong("collection_id"), folderId);
    }

    private static RequestSummary summary(ResultSet row) throws SQLException {
        return new RequestSummary(row.getLong("id"), location(row, "folder_id"),
                row.getString("name"), row.getString("method"));
    }

    private static String requiredName(String name) {
        String clean = name.strip();
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Informe um nome.");
        }
        return clean;
    }

    private static <T> List<T> read(Connection connection, String sql, RowReader<T> reader) throws SQLException {
        List<T> values = new ArrayList<>();
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                values.add(reader.read(rows));
            }
        }
        return values;
    }

    @FunctionalInterface
    private interface RowReader<T> {
        T read(ResultSet row) throws SQLException;
    }

    public enum Kind {
        COLLECTION("collections"), FOLDER("folders"), REQUEST("requests");

        private final String table;

        Kind(String table) {
            this.table = table;
        }
    }

    public record Item(Kind kind, long id) {}
    public record Deletion(Item item, String name, Set<Long> folders, Set<Long> requests) {}
    public record Environments(List<Environment> items, long activeId) {}
}
