package us.zoom.data.dfence.providers.snowflake;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import us.zoom.data.dfence.providers.snowflake.grant.builder.SnowflakeGrantBuilder;
import us.zoom.data.dfence.providers.snowflake.grant.builder.SnowflakePermissionGrantBuilder;
import us.zoom.data.dfence.providers.snowflake.grant.builder.options.SnowflakeGrantBuilderOptions;
import us.zoom.data.dfence.providers.snowflake.models.SnowflakeGrantModel;
import us.zoom.data.dfence.test.fixtures.resultset.MockResultSet;
import us.zoom.data.dfence.test.fixtures.resultset.MockResultSet.I;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class SnowflakeGrantsServiceTest {
    AutoCloseable mocks;

    @Mock
    SnowflakeConnectionService snowflakeConnectionService;

    @Mock
    Connection snowflakeConnection;

    @InjectMocks
    SnowflakeGrantsService snowflakeGrantsService;

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        when(snowflakeConnectionService.connection()).thenReturn(snowflakeConnection);
    }

    @Test
    void getGrants() throws SQLException {
        String roleName = "MOCK_ROLE";
        Boolean skipUnkownTypes = true;
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class)) {
            try (Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
                when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
                List columnNames = List.of(
                        "privilege",
                        "granted_on",
                        "name",
                        "granted_to",
                        "grantee_name",
                        "grant_option");
                when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                        List.of(
                                List.of(
                                        new I("SELECT"),
                                        new I("TABLE"),
                                        new I("MOCK_DB.MOCK_SCHEMA.MOCK_TABLE"),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false)), List.of(
                                        new I("INVALID_PRIVILEGE"),
                                        new I("TABLE"),
                                        new I("MOCK_TABLE"),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false))), columnNames));
                when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columnNames));
                SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
                SnowflakeGrantBuilder builder = new SnowflakePermissionGrantBuilder(new SnowflakeGrantModel(
                        "SELECT",
                        "TABLE",
                        "MOCK_DB.MOCK_SCHEMA.MOCK_TABLE",
                        "ROLE",
                        "MOCK_ROLE",
                        false,
                        false,
                        false), options);
                Map<String, SnowflakeGrantBuilder> expected = Map.of(builder.getKey(), builder);
                Map<String, SnowflakeGrantBuilder> actual = snowflakeGrantsService.getGrants(roleName, skipUnkownTypes);
                assertEquals(expected, actual);
            }
        }
    }

    @Test
    void dynamicTableShowGrantsMatchesDesiredKey() throws SQLException {
        // SHOW GRANTS reports dynamic tables as DYNAMIC_TABLE. The imported key must match the desired key,
        // otherwise the same grant is re-issued on every run.
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class);
             Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
            when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
            List<String> columns = List.of("privilege", "granted_on", "name", "granted_to", "grantee_name", "grant_option");
            when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                    List.of(List.of(new I("OWNERSHIP"), new I("DYNAMIC_TABLE"),
                            new I("MOCK_DB.MOCK_SCHEMA.MOCK_DT"), new I("ROLE"),
                            new I("MOCK_ROLE"), new I(false))), columns));
            when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columns));

            SnowflakeGrantBuilder desired = SnowflakeGrantBuilder.fromGrant(new SnowflakeGrantModel(
                    "OWNERSHIP", "DYNAMIC_TABLE", "MOCK_DB.MOCK_SCHEMA.MOCK_DT",
                    "ROLE", "MOCK_ROLE", false, false, false));
            Map<String, SnowflakeGrantBuilder> imported = snowflakeGrantsService.getGrants("MOCK_ROLE", true);

            assertEquals(List.of(desired.getKey()), List.copyOf(imported.keySet()));
        }
    }

    @Test
    void cortexSearchServiceMonitorShowGrantsMatchesDesiredKey() throws SQLException {
        // SHOW GRANTS ON/TO reports the type as CORTEX_SEARCH_SERVICE. The imported key must match the
        // desired key, otherwise the same grant is re-issued on every run.
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class);
             Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
            when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
            List<String> columns = List.of("privilege", "granted_on", "name", "granted_to", "grantee_name", "grant_option");
            when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                    List.of(List.of(new I("MONITOR"), new I("CORTEX_SEARCH_SERVICE"),
                            new I("MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE"), new I("ROLE"),
                            new I("MOCK_ROLE"), new I(false))), columns));
            when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columns));

            SnowflakeGrantBuilder desired = SnowflakeGrantBuilder.fromGrant(new SnowflakeGrantModel(
                    "MONITOR", "CORTEX_SEARCH_SERVICE", "MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE",
                    "ROLE", "MOCK_ROLE", false, false, false));
            Map<String, SnowflakeGrantBuilder> imported = snowflakeGrantsService.getGrants("MOCK_ROLE", true);

            assertEquals(List.of(desired.getKey()), List.copyOf(imported.keySet()));
        }
    }

    @Test
    void cortexSearchServiceShowGrantsMatchesDesiredKey() throws SQLException {
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class);
             Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
            when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
            List<String> columns = List.of("privilege", "granted_on", "name", "granted_to", "grantee_name", "grant_option");
            when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                    List.of(List.of(new I("USAGE"), new I("CORTEX SEARCH SERVICE"),
                            new I("MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE"), new I("ROLE"),
                            new I("MOCK_ROLE"), new I(false))), columns));
            when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columns));

            SnowflakeGrantBuilder desired = SnowflakeGrantBuilder.fromGrant(new SnowflakeGrantModel(
                    "USAGE", "CORTEX_SEARCH_SERVICE", "MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE",
                    "ROLE", "MOCK_ROLE", false, false, false));
            Map<String, SnowflakeGrantBuilder> imported = snowflakeGrantsService.getGrants("MOCK_ROLE", true);

            assertEquals(List.of(desired.getKey()), List.copyOf(imported.keySet()));
        }
    }

    @Test
    void getGrantsDuplicateKey() throws SQLException {
        String roleName = "MOCK_ROLE";
        Boolean skipUnkownTypes = true;
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class)) {
            try (Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
                when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
                List columnNames = List.of(
                        "privilege",
                        "granted_on",
                        "name",
                        "granted_to",
                        "grantee_name",
                        "grant_option");
                when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                        List.of(
                                List.of(
                                        new I("SELECT"),
                                        new I("TABLE"),
                                        new I("MOCK_DB.MOCK_SCHEMA.MOCK_TABLE"),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false)), List.of(
                                        new I("SELECT"),
                                        new I("TABLE"),
                                        new I("MOCK_DB.MOCK_SCHEMA.MOCK_TABLE"),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false))), columnNames));
                when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columnNames));
                SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
                SnowflakeGrantBuilder builder = new SnowflakePermissionGrantBuilder(new SnowflakeGrantModel(
                        "SELECT",
                        "TABLE",
                        "MOCK_DB.MOCK_SCHEMA.MOCK_TABLE",
                        "ROLE",
                        "MOCK_ROLE",
                        false,
                        false,
                        false), options);
                Map<String, SnowflakeGrantBuilder> expected = Map.of(builder.getKey(), builder);
                Map<String, SnowflakeGrantBuilder> actual = snowflakeGrantsService.getGrants(roleName, skipUnkownTypes);
                assertEquals(expected, actual);
            }
        }
    }

    @Test
    void getGrantsWithNewFormatProcedureName() throws SQLException {
        String roleName = "MOCK_ROLE";
        Boolean skipUnkownTypes = true;
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class)) {
            try (Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
                when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
                List columnNames = List.of(
                        "privilege",
                        "granted_on",
                        "name",
                        "granted_to",
                        "grantee_name",
                        "grant_option");
                // BCR-2190: New format — DB.SCHEMA.NAME(TYPES) without quotes, arg names, or return type
                when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                        List.of(
                                List.of(
                                        new I("USAGE"),
                                        new I("PROCEDURE"),
                                        new I("MOCK_DB.MOCK_SCHEMA.MOCK_PROC(VARCHAR, NUMBER)"),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false))),
                        columnNames));
                when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columnNames));
                SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
                SnowflakeGrantBuilder builder = new SnowflakePermissionGrantBuilder(new SnowflakeGrantModel(
                        "USAGE",
                        "PROCEDURE",
                        "MOCK_DB.MOCK_SCHEMA.MOCK_PROC(VARCHAR, NUMBER)",
                        "ROLE",
                        "MOCK_ROLE",
                        false,
                        false,
                        false), options);
                Map<String, SnowflakeGrantBuilder> expected = Map.of(builder.getKey(), builder);
                Map<String, SnowflakeGrantBuilder> actual = snowflakeGrantsService.getGrants(roleName, skipUnkownTypes);
                assertEquals(expected, actual);
            }
        }
    }

    @Test
    void getGrantsWithOldFormatProcedureName() throws SQLException {
        String roleName = "MOCK_ROLE";
        Boolean skipUnkownTypes = true;
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class)) {
            try (Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
                when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
                List columnNames = List.of(
                        "privilege",
                        "granted_on",
                        "name",
                        "granted_to",
                        "grantee_name",
                        "grant_option");
                // Old format — DB.SCHEMA."NAME(ARG_NAME TYPE, ...):RETURN_TYPE"
                when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                        List.of(
                                List.of(
                                        new I("USAGE"),
                                        new I("PROCEDURE"),
                                        new I("MOCK_DB.MOCK_SCHEMA.\"MOCK_PROC(FROM_TABLE VARCHAR, COUNT NUMBER):VARCHAR\""),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false))),
                        columnNames));
                when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columnNames));
                SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
                SnowflakeGrantBuilder builder = new SnowflakePermissionGrantBuilder(new SnowflakeGrantModel(
                        "USAGE",
                        "PROCEDURE",
                        "MOCK_DB.MOCK_SCHEMA.MOCK_PROC(VARCHAR, NUMBER)",
                        "ROLE",
                        "MOCK_ROLE",
                        false,
                        false,
                        false), options);
                Map<String, SnowflakeGrantBuilder> expected = Map.of(builder.getKey(), builder);
                Map<String, SnowflakeGrantBuilder> actual = snowflakeGrantsService.getGrants(roleName, skipUnkownTypes);
                assertEquals(expected, actual);
            }
        }
    }

    @Test
    void filterUnsupportedObjectGrantType() throws SQLException {
        String roleName = "MOCK_ROLE";
        Boolean skipUnkownTypes = true;
        try (Statement currentGrantsStatement = Mockito.mock(Statement.class)) {
            try (Statement futureGrantsStatement = Mockito.mock(Statement.class)) {
                when(snowflakeConnection.createStatement()).thenReturn(currentGrantsStatement, futureGrantsStatement);
                List columnNames = List.of(
                        "privilege",
                        "granted_on",
                        "name",
                        "granted_to",
                        "grantee_name",
                        "grant_option");
                when(currentGrantsStatement.getResultSet()).thenReturn(new MockResultSet(
                        List.of(
                                List.of(
                                        new I("SELECT"),
                                        new I("TABLE"),
                                        new I("MOCK_DB.MOCK_SCHEMA.MOCK_TABLE"),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false)), List.of(
                                        new I("OWNERSHIP"),
                                        new I("DIRECTORY_TABLE"),
                                        new I("DEV_ZOOM_DATA.STREAMLIT_APPS.\"DIRECTORY_TB_\"\"FOV76IX1A0QDJ719 (Stage)\"\"_34537889316558814\""),
                                        new I("ROLE"),
                                        new I("MOCK_ROLE"),
                                        new I(false))), columnNames));
                when(futureGrantsStatement.getResultSet()).thenReturn(new MockResultSet(List.of(), columnNames));
                SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
                SnowflakeGrantBuilder builder = new SnowflakePermissionGrantBuilder(new SnowflakeGrantModel(
                        "SELECT",
                        "TABLE",
                        "MOCK_DB.MOCK_SCHEMA.MOCK_TABLE",
                        "ROLE",
                        "MOCK_ROLE",
                        false,
                        false,
                        false), options);
                Map<String, SnowflakeGrantBuilder> expected = Map.of(builder.getKey(), builder);
                Map<String, SnowflakeGrantBuilder> actual = snowflakeGrantsService.getGrants(roleName, skipUnkownTypes);
                assertEquals(expected, actual);
            }
        }
    }
}
