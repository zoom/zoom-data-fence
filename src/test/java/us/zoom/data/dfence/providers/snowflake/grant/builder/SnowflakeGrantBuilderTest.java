package us.zoom.data.dfence.providers.snowflake.grant.builder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import us.zoom.data.dfence.exception.NoGrantBuilderError;
import us.zoom.data.dfence.exception.RbacDataError;
import us.zoom.data.dfence.playbook.model.PlaybookPrivilegeGrant;
import us.zoom.data.dfence.providers.snowflake.grant.builder.options.SnowflakeGrantBuilderOptions;
import us.zoom.data.dfence.providers.snowflake.models.SnowflakeGrantModel;
import us.zoom.data.dfence.test.fixtures.GrantTestDataLoader;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for SnowflakeGrantBuilder.
 * 
 * This class contains both parameterized YAML-driven tests and non-parameterized tests.
 * 
 * Parameterized tests use YAML files for test data located in:
 * src/test/resources/test-data/grant-builder/
 * 
 * The YAML structure is organized to match Snowflake documentation:
 * https://docs.snowflake.com/en/sql-reference/sql/grant-privilege
 * 
 * To add new parameterized tests:
 * 1. Open the appropriate YAML file (e.g., grant-revoke-statements.yml)
 * 2. Add a new test case following the existing pattern
 * 3. Reference the Snowflake documentation for the correct privilege and object type
 * 4. Run the tests - they will automatically pick up the new test case
 */
class SnowflakeGrantBuilderTest {

    @Test
    void dynamicTableTypeResolvesBothSpellings() {
        assertEquals("DYNAMIC_TABLE", SnowflakeObjectType.fromString("DYNAMIC TABLE").name());
        assertEquals("DYNAMIC_TABLE", SnowflakeObjectType.fromString("DYNAMIC_TABLE").name());
        assertEquals("DYNAMIC TABLES", SnowflakeObjectType.DYNAMIC_TABLE.getObjectTypePlural());
    }

    @Test
    void dynamicTableOwnershipTransfer() {
        SnowflakeGrantModel grant = new SnowflakeGrantModel("OWNERSHIP", "DYNAMIC_TABLE",
                "MOCK_DB.MOCK_SCHEMA.MOCK_DT", "ROLE", "MOCK_ROLE", false, false, false);
        assertEquals(List.of("GRANT OWNERSHIP ON DYNAMIC TABLE "
                        + "\"MOCK_DB\".\"MOCK_SCHEMA\".\"MOCK_DT\" TO ROLE MOCK_ROLE COPY CURRENT GRANTS;"),
                SnowflakeGrantBuilder.fromGrant(grant).getGrantStatements());
    }

    @Test
    void dynamicTableRejectsTableOnlyPrivileges() {
        // Snowflake rejects e.g. REFERENCES/UPDATE on dynamic tables, so these must not be considered valid.
        for (String privilege : List.of("REFERENCES", "UPDATE", "INSERT")) {
            SnowflakeGrantModel grant = new SnowflakeGrantModel(privilege, "DYNAMIC_TABLE",
                    "MOCK_DB.MOCK_SCHEMA.MOCK_DT", "ROLE", "MOCK_ROLE", false, false, false);
            assertThrows(RuntimeException.class, () -> SnowflakeGrantBuilder.fromGrant(grant));
        }
    }

    @Test
    void cortexSearchServiceTypeResolvesBothSpellings() {
        assertEquals("CORTEX_SEARCH_SERVICE", SnowflakeObjectType.fromString("CORTEX SEARCH SERVICE").name());
        assertEquals("CORTEX_SEARCH_SERVICE", SnowflakeObjectType.fromString("CORTEX_SEARCH_SERVICE").name());
    }

    @Test
    void cortexSearchServiceDirectPrivileges() {
        for (String privilege : List.of("USAGE", "OPERATE", "MONITOR")) {
            SnowflakeGrantModel grant = new SnowflakeGrantModel(privilege, "CORTEX_SEARCH_SERVICE",
                    "MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE", "ROLE", "MOCK_ROLE", false, false, false);
            assertEquals(List.of("GRANT " + privilege + " ON CORTEX SEARCH SERVICE "
                            + "\"MOCK_DB\".\"MOCK_SCHEMA\".\"SEARCH_SERVICE\" TO ROLE MOCK_ROLE;"),
                    SnowflakeGrantBuilder.fromGrant(grant).getGrantStatements());
        }
    }

    @Test
    void cortexSearchServiceOwnershipTransfer() {
        SnowflakeGrantModel grant = new SnowflakeGrantModel("OWNERSHIP", "CORTEX_SEARCH_SERVICE",
                "MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE", "ROLE", "MOCK_ROLE", false, false, false);
        assertEquals(List.of("GRANT OWNERSHIP ON CORTEX SEARCH SERVICE "
                        + "\"MOCK_DB\".\"MOCK_SCHEMA\".\"SEARCH_SERVICE\" TO ROLE MOCK_ROLE COPY CURRENT GRANTS;"),
                SnowflakeGrantBuilder.fromGrant(grant).getGrantStatements());
    }

    @Test
    void cortexSearchServiceFutureMonitor() {
        SnowflakeGrantModel grant = new SnowflakeGrantModel("MONITOR", "CORTEX_SEARCH_SERVICE",
                "MOCK_DB.MOCK_SCHEMA.<CORTEX_SEARCH_SERVICE>", "ROLE", "MOCK_ROLE", false, true, false);
        assertEquals(List.of("GRANT MONITOR ON FUTURE CORTEX SEARCH SERVICES IN SCHEMA "
                        + "\"MOCK_DB\".\"MOCK_SCHEMA\" TO ROLE MOCK_ROLE;"),
                SnowflakeGrantBuilder.fromGrant(grant).getGrantStatements());
    }

    @Test
    void cortexSearchServiceRejectsUnsupportedPrivileges() {
        for (String privilege : List.of("SELECT", "REFERENCES")) {
            SnowflakeGrantModel grant = new SnowflakeGrantModel(privilege, "CORTEX_SEARCH_SERVICE",
                    "MOCK_DB.MOCK_SCHEMA.SEARCH_SERVICE", "ROLE", "MOCK_ROLE", false, false, false);
            assertThrows(RuntimeException.class, () -> SnowflakeGrantBuilder.fromGrant(grant));
        }
    }

    @Test
    void cortexSearchServiceFutureUsage() {
        SnowflakeGrantModel grant = new SnowflakeGrantModel("USAGE", "CORTEX_SEARCH_SERVICE",
                "MOCK_DB.MOCK_SCHEMA.<CORTEX_SEARCH_SERVICE>", "ROLE", "MOCK_ROLE", false, true, false);
        assertEquals(List.of("GRANT USAGE ON FUTURE CORTEX SEARCH SERVICES IN SCHEMA "
                        + "\"MOCK_DB\".\"MOCK_SCHEMA\" TO ROLE MOCK_ROLE;"),
                SnowflakeGrantBuilder.fromGrant(grant).getGrantStatements());
    }

    /**
     * Tests that invalid privileges are handled correctly when suppressInvalidPrivilege is true.
     * This test is not suitable for the YAML-driven approach as it tests error handling behavior.
     */
    @Test
    void fromGrantNoGrantBuilderSuppressInvalidPrivilege() {
        SnowflakeGrantModel grantModel = new SnowflakeGrantModel(
                "INVALID PRIVILEGE",
                "TABLE",
                "FOO.BAR.ZAR",
                "ROLE",
                "MOCK_ROLE",
                false,
                false,
                false);
        SnowflakeGrantBuilder result = SnowflakeGrantBuilder.fromGrant(grantModel, true);
        assertNull(result);
    }

    /**
     * Tests that an invalid object type raises NoGrantBuilderError.
     */
    @Test
    void fromGrantInvalidObjectTypeRaisesNoGrantBuilderError() {
        SnowflakeGrantModel grantModel = new SnowflakeGrantModel(
                "SELECT",
                "INVALID_OBJECT_TYPE",
                "FOO.BAR.ZAR",
                "ROLE",
                "MOCK_ROLE",
                false,
                false,
                false);
        NoGrantBuilderError error = assertThrows(NoGrantBuilderError.class, () -> {
            SnowflakeGrantBuilder.fromGrant(grantModel);
        });
        assertEquals("Invalid object type INVALID_OBJECT_TYPE", error.getMessage());
    }

    /**
     * Tests that when an invalid object type is provided but suppressErrors is true, it returns null.
     */
    @Test
    void fromGrantInvalidObjectTypeWithSuppressErrorsReturnsNull() {
        SnowflakeGrantModel grantModel = new SnowflakeGrantModel(
                "SELECT",
                "INVALID_OBJECT_TYPE",
                "FOO.BAR.ZAR",
                "ROLE",
                "MOCK_ROLE",
                false,
                false,
                false);
        SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
        options.setSuppressErrors(true);
        SnowflakeGrantBuilder result = SnowflakeGrantBuilder.fromGrant(grantModel, options);
        assertNull(result);
    }

    @Test
    void fromGrantInvalidObjectGrantWithSuppressErrorsReturnsNull() {
        SnowflakeGrantModel grantModel = new SnowflakeGrantModel(
                "OWNERSHIP",
                "MODEL",
                "FOO.BAR.ZAR",
                "ROLE",
                "MOCK_ROLE",
                false,
                false,
                false);
        SnowflakeGrantBuilderOptions options = new SnowflakeGrantBuilderOptions();
        options.setSuppressErrors(true);
        SnowflakeGrantBuilder result = SnowflakeGrantBuilder.fromGrant(grantModel, options);
        assertNull(result);
    }

    /**
     * Tests that grant and revoke statements are generated correctly.
     * Test cases are defined in grant-revoke-statements.yml
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("grantRevokeStatementsTestData")
    void grantRevokeStatements(GrantTestDataLoader.GrantRevokeStatementsTestData testData) {
        SnowflakeGrantBuilder builder = SnowflakeGrantBuilder.fromGrant(testData.grantModel());
        List<String> grantStatements = builder.getGrantStatements();
        List<String> revokeStatements = builder.getRevokeStatements();
        
        assertEquals(testData.expectedGrantStatements(), grantStatements,
                "Grant statement mismatch for: " + testData.name());
        assertEquals(testData.expectedRevokeStatements(), revokeStatements,
                "Revoke statement mismatch for: " + testData.name());
    }

    /**
     * Tests that the correct grant builder class is selected for different grant types.
     * Test cases are defined in fixture-grants.yml
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("fixtureGrantsTestData")
    void fromGrant(GrantTestDataLoader.FixtureGrantTestData testData) throws RbacDataError {
        SnowflakeGrantBuilder builder = SnowflakeGrantBuilder.fromGrant(testData.grantModel());
        assertInstanceOf(testData.expectedBuilderClass(), builder,
                "Expected builder class mismatch for: " + testData.name());
    }

    @Test
    void agentGrantBuilderFromSnowflakeGrantModel() {
        SnowflakeGrantModel grantModel = new SnowflakeGrantModel(
                "USAGE",
                "AGENT",
                "MOCK_DB.MOCK_SCHEMA.<CORTEX_AGENT>",
                "ROLE",
                "MOCK_ROLE",
                false,
                true,
                false
        );
        SnowflakeGrantBuilder builder = SnowflakeGrantBuilder.fromGrant(grantModel);
        assertNotNull(builder);
    }

    /**
     * Tests conversion from SnowflakeGrantModel to PlaybookPrivilegeGrant.
     * Test cases are defined in playbook-privilege-grants.yml
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("playbookPrivilegeGrantTestData")
    void playbookPrivilegeGrant(GrantTestDataLoader.PlaybookPrivilegeGrantTestData testData) {
        SnowflakeGrantBuilder builder = SnowflakeGrantBuilder.fromGrant(testData.grantModel());
        PlaybookPrivilegeGrant actual = builder.playbookPrivilegeGrant();
        assertEquals(testData.expectedPlaybookGrant(), actual,
                "PlaybookPrivilegeGrant mismatch for: " + testData.name());
    }

    static Stream<GrantTestDataLoader.GrantRevokeStatementsTestData> grantRevokeStatementsTestData() {
        return GrantTestDataLoader.loadGrantRevokeStatements();
    }

    static Stream<GrantTestDataLoader.FixtureGrantTestData> fixtureGrantsTestData() {
        return GrantTestDataLoader.loadFixtureGrants();
    }

    static Stream<GrantTestDataLoader.PlaybookPrivilegeGrantTestData> playbookPrivilegeGrantTestData() {
        return GrantTestDataLoader.loadPlaybookPrivilegeGrants();
    }
}
