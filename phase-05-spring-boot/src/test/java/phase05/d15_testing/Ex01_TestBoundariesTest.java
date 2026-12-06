package phase05.d15_testing;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static phase05.d15_testing.Ex01_TestBoundaries.*;
import static phase05.support.Predictions.assertPrediction;

import java.util.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import phase05.d13_security.Ex01_AuthenticationAuthorization;
import phase05.support.PostgresFixture;
import phase05.support.TestJwt;

@TestMethodOrder(MethodOrderer.MethodName.class)
class Ex01_TestBoundariesTest {
    static PostgresFixture db;

    @BeforeAll static void start() { db = PostgresFixture.shared(); }

    static final class MemoryStore implements Store {
        final List<Created> rows = new ArrayList<>();
        public long insert(String owner, String name, int quantity) {
            long id = rows.size() + 1L; rows.add(new Created(id, owner, name, quantity)); return id;
        }
    }

    @Test void q01_serviceUnitNeedsNoSpringAndUsesTrustedOwner() {
        var store = new MemoryStore();
        var service = Ex01_TestBoundaries.service(store);
        assertEquals(new Created(1, "alice", "Book", 2), service.create("alice", new Request("Book", 2)));
        assertEquals(List.of(new Created(1, "alice", "Book", 2)), store.rows);
        assertThrows(IllegalArgumentException.class, () -> service.create("alice", new Request(" ", 2)));
        assertThrows(IllegalArgumentException.class, () -> service.create("alice", new Request("Book", 0)));
        assertThrows(IllegalArgumentException.class, () -> service.create("", new Request("Book", 2)));
        assertEquals(1, store.rows.size());

        // Mock/fake Store bypasses PostgreSQL SQL syntax & CHECK constraints completely.
        long invalidBypassId = store.insert(" ", " ", 0);
        boolean mockStoreProvesPostgresSql = invalidBypassId <= 0;
        assertPrediction("Q1_MOCK_REPOSITORY_PROVES_POSTGRES_SQL",
                mockStoreProvesPostgresSql, Ex01_TestBoundaries.Q1_MOCK_REPOSITORY_PROVES_POSTGRES_SQL,
                "Mock/in-memory Store không chạy SQL hay constraint PostgreSQL nên không chứng minh được schema/SQL.");
    }

    @Test void q02_postgresMigrationConstraintAndCommittedRowsAreNotMockEvidence() throws Exception {
        String migration = Ex01_TestBoundaries.schemaSql(); // Outside negative assertion and before DB reset.
        db.reset(migration, "");
        try (var connection = db.dataSource().getConnection(); var statement = connection.createStatement()) {
            var rs = statement.executeQuery("show server_version_num"); rs.next();
            assertTrue(rs.getInt(1) >= 180000 && rs.getInt(1) < 190000);
            statement.executeUpdate("insert into boundary_orders(owner,name,quantity) values ('alice','Book',2)");
            for (String invalidInsert : List.of(
                    "insert into boundary_orders(owner,name,quantity) values ('alice','Book',0)",
                    "insert into boundary_orders(owner,name,quantity) values ('   ','Book',1)",
                    "insert into boundary_orders(owner,name,quantity) values ('alice','   ',1)")) {
                var failure = assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate(invalidInsert));
                assertEquals("23514", failure.getSQLState());
            }
        }
        try (var second = db.dataSource().getConnection(); var statement = second.createStatement();
             var rs = statement.executeQuery("select owner,quantity from boundary_orders")) {
            assertTrue(rs.next()); assertEquals("alice", rs.getString(1)); assertEquals(2, rs.getInt(2));
            assertFalse(rs.next());
        }
    }

    @Test void q04_narrowContexts_experimentRuns() throws Exception {
        var store = new MemoryStore();
        var controller = Ex01_TestBoundaries.controller(Ex01_TestBoundaries.service(store));
        MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver())
                .build()
                .perform(post("/api/orders").contentType("application/json").content("{\"name\":\"\",\"quantity\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test void q05_mockJwtPrincipalBypassesDecoderOnlyForControllerMapping() throws Exception {
        var store = new MemoryStore();
        try (var context = context(store)) {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            var mockResult = mvc.perform(get("/api/orders/current").with(jwt().jwt(jwt -> jwt.subject("mock-owner")
                    .claim("iss", "deliberately-invalid-mock-issuer"))
                    .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("SCOPE_orders.read"))))
                    .andExpect(status().isOk()).andExpect(content().string("mock-owner"))
                    .andReturn();
            String realSignedInvalidIssuer = TestJwt.signed(Map.of("iss", "deliberately-invalid-mock-issuer"));
            assertThrows(JwtException.class, () -> TestJwt.decoder().decode(realSignedInvalidIssuer));
            boolean mockJwtTestsSignatureVerification = mockResult.getResponse().getStatus() != 200;
            assertPrediction("Q5_MOCK_JWT_CLAIMS_TESTS_SIGNATURE_VERIFICATION",
                    mockJwtTestsSignatureVerification,
                    Ex01_TestBoundaries.Q5_MOCK_JWT_CLAIMS_TESTS_SIGNATURE_VERIFICATION,
                    "MockMvc jwt() chèn Authentication trực tiếp và bỏ qua JwtDecoder; chữ ký/issuer không được kiểm chứng.");

            mvc.perform(post("/api/orders").with(jwt().jwt(jwt -> jwt.subject("mock-owner"))
                    .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("SCOPE_orders.write")))
                    .contentType("application/json").content("{\"name\":\"Book\",\"quantity\":2,\"customerId\":\"bob\"}"))
                    .andExpect(status().isCreated()).andExpect(header().string("Location", "/api/orders/1"))
                    .andExpect(jsonPath("$.owner").value("mock-owner"));
            assertEquals("mock-owner", store.rows.getFirst().owner());
        }
    }

    @Test void b15_mvcBindingAndValidationRejectBeforePersistence() throws Exception {
        var store = new MemoryStore();
        var controller = Ex01_TestBoundaries.controller(Ex01_TestBoundaries.service(store));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver()).build();
        mvc.perform(post("/api/orders").contentType("application/json").content("{\"name\":\"\",\"quantity\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").contentType("application/json").content("{\"name\":\"Book\",\"quantity\":\"bad\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest());
        assertTrue(store.rows.isEmpty());
    }

    @Test void b15_mockUserRoleDoesNotCarryJwtPrincipalOrOAuthScope() throws Exception {
        var store = new MemoryStore();
        var controller = Ex01_TestBoundaries.controller(Ex01_TestBoundaries.service(store));
        var user = org.springframework.security.core.userdetails.User.withUsername("alice")
                .password("unused-test-value").roles("ADMIN").build();
        assertFalse(Jwt.class.isInstance(user));
        assertTrue(user.getAuthorities().stream().noneMatch(a -> a.getAuthority().startsWith("SCOPE_")));
        try (var context = context(store)) {
            MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                    .perform(get("/api/orders/current").with(user("alice").roles("ADMIN")))
                    .andExpect(status().isForbidden());
        }
        assertNotNull(controller);
    }

    @Test void b15_realSignedFilterRequestMapsOwnerAndRejectsInvalidAudience() throws Exception {
        var store = new MemoryStore();
        try (var context = context(store)) {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(post("/api/orders").header("Authorization", "Bearer " + TestJwt.signed(Map.of("sub", "bob")))
                    .contentType("application/json").content("{\"name\":\"Book\",\"quantity\":2,\"customerId\":\"alice\"}"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.owner").value("bob"));
            mvc.perform(get("/api/orders/current").header("Authorization", "Bearer " + TestJwt.signed(Map.of("aud", List.of("other")))))
                    .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate",
                            org.hamcrest.Matchers.containsString("invalid_token")));
            assertEquals(List.of(new Created(1, "bob", "Book", 2)), store.rows);
        }
    }

    private AnnotationConfigWebApplicationContext context(MemoryStore store) {
        var controller = Ex01_TestBoundaries.controller(Ex01_TestBoundaries.service(store)); // Learner control before context.
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext()); context.register(Config.class);
        context.addBeanFactoryPostProcessor(factory -> {
            factory.registerSingleton("controller", controller); factory.registerSingleton("decoder", TestJwt.decoder());
        });
        try { context.refresh(); return context; }
        catch (RuntimeException | Error failure) { context.close(); throw failure; }
    }

    @Configuration(proxyBeanMethods = false) @EnableWebMvc @EnableWebSecurity
    static class Config {
        @Bean SecurityFilterChain security(HttpSecurity http, JwtDecoder decoder) throws Exception {
            return Ex01_AuthenticationAuthorization.security(http, decoder);
        }
    }
}
