package org.opengroup.osdu.entitlements.v2.swagger;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.junit.Test;
import org.opengroup.osdu.core.common.model.http.DpsHeaders;
import org.opengroup.osdu.core.common.openapi.OpenApiContractProperties;
import org.opengroup.osdu.core.common.openapi.web.AuthorizationHeaderEnforcementFilter;
import org.opengroup.osdu.entitlements.v2.api.HealthChecksApi;
import org.opengroup.osdu.entitlements.v2.api.InfoApi;
import org.opengroup.osdu.entitlements.v2.api.ListGroupOnBehalfOfApi;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DataPartitionHeaderOperationCustomizerTest {

    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final List<String> publicPaths = AuthorizationHeaderEnforcementFilter.DEFAULT_PUBLIC_PATHS;

    @Test
    public void skipsInfoEndpoint() throws Exception {
        HandlerMethod handler = new HandlerMethod(new InfoApi(), InfoApi.class.getMethod("info"));
        assertTrue(DataPartitionHeaderOperationCustomizer.matchesPublicPath(handler, publicPaths, pathMatcher));
        assertNull(customize(handler).getParameters());
    }

    @Test
    public void skipsHealthChecks() throws Exception {
        HandlerMethod liveness = new HandlerMethod(
                new HealthChecksApi(), HealthChecksApi.class.getMethod("livenessCheck"));
        HandlerMethod readiness = new HandlerMethod(
                new HealthChecksApi(), HealthChecksApi.class.getMethod("readinessCheck"));
        assertTrue(DataPartitionHeaderOperationCustomizer.matchesPublicPath(liveness, publicPaths, pathMatcher));
        assertTrue(DataPartitionHeaderOperationCustomizer.matchesPublicPath(readiness, publicPaths, pathMatcher));
    }

    @Test
    public void addsDataPartitionIdForProtectedApi() throws Exception {
        HandlerMethod handler = new HandlerMethod(
                new ListGroupOnBehalfOfApi(null, null, null),
                ListGroupOnBehalfOfApi.class.getMethod(
                        "listAllPartitionGroups", String.class, String.class, Integer.class));
        assertFalse(DataPartitionHeaderOperationCustomizer.matchesPublicPath(handler, publicPaths, pathMatcher));
        Operation operation = customize(handler);
        assertTrue(operation.getParameters().stream()
                .anyMatch(parameter -> DpsHeaders.DATA_PARTITION_ID.equals(parameter.getName())));
    }

    @Test
    public void usesConfiguredPublicPathsWhenPresent() {
        OpenApiContractProperties properties = new OpenApiContractProperties();
        properties.setPublicPaths(List.of("/custom-public"));
        assertTrue(DataPartitionHeaderOperationCustomizer.resolvePublicPaths(properties)
                .contains("/custom-public"));
    }

    @Test
    public void fallsBackToDefaultPublicPathsWhenConfiguredListIsNullOrEmpty() {
        OpenApiContractProperties withoutPaths = new OpenApiContractProperties();
        withoutPaths.setPublicPaths(null);
        OpenApiContractProperties withEmptyPaths = new OpenApiContractProperties();
        withEmptyPaths.setPublicPaths(List.of());

        assertEquals(publicPaths, DataPartitionHeaderOperationCustomizer.resolvePublicPaths(withoutPaths));
        assertEquals(publicPaths, DataPartitionHeaderOperationCustomizer.resolvePublicPaths(withEmptyPaths));
    }

    @Test
    public void appendsRequiredDataPartitionHeaderToExistingParameters() throws Exception {
        Parameter cursor = new Parameter().name("cursor").in("query");
        Operation operation = new Operation().addParametersItem(cursor);

        Operation customized = DataPartitionHeaderOperationCustomizer.create(null)
                .customize(operation, handler(new TrailingSlashController(), "items"));

        assertEquals(2, customized.getParameters().size());
        assertEquals(cursor, customized.getParameters().get(0));
        Parameter header = customized.getParameters().get(1);
        assertEquals(DpsHeaders.DATA_PARTITION_ID, header.getName());
        assertEquals("header", header.getIn());
        assertEquals(Boolean.TRUE, header.getRequired());
        assertEquals("Tenant Id", header.getDescription());
        assertTrue(header.getSchema() instanceof StringSchema);
    }

    @Test
    public void skipsHeaderOnlyForHandlersUnderConfiguredPublicPaths() throws Exception {
        OpenApiContractProperties properties = new OpenApiContractProperties();
        properties.setPublicPaths(List.of("/public-api/**"));
        OperationCustomizer customizer = DataPartitionHeaderOperationCustomizer.create(properties);

        Operation publicOperation = customizer.customize(
                new Operation(), handler(new InterfaceMappedController(), "ping"));
        Operation protectedOperation = customizer.customize(
                new Operation(), handler(new TrailingSlashController(), "items"));

        assertNull(publicOperation.getParameters());
        assertEquals(DpsHeaders.DATA_PARTITION_ID, protectedOperation.getParameters().get(0).getName());
    }

    @Test
    public void resolvesClassLevelMappingDeclaredOnControllerInterface() throws Exception {
        assertEquals(Set.of("/public-api/ping"), resolvedPaths(new InterfaceMappedController(), "ping"));
    }

    @Test
    public void joinsClassAndMethodPathsWithSingleSeparator() throws Exception {
        assertEquals(Set.of("/api/items"), resolvedPaths(new TrailingSlashController(), "items"));
    }

    @Test
    public void usesClassPathWhenMethodMappingHasNoPath() throws Exception {
        assertEquals(Set.of("/api"), resolvedPaths(new RelativeClassPathController(), "root"));
    }

    @Test
    public void normalizesMethodPathsWhenControllerHasNoClassMapping() throws Exception {
        assertEquals(Set.of("/"), resolvedPaths(new UnmappedController(), "root"));
        assertEquals(Set.of("/relative"), resolvedPaths(new UnmappedController(), "relative"));
    }

    private static Operation customize(HandlerMethod handlerMethod) {
        OperationCustomizer customizer = DataPartitionHeaderOperationCustomizer.create(null);
        return customizer.customize(new Operation(), handlerMethod);
    }

    private static HandlerMethod handler(Object controller, String methodName) throws NoSuchMethodException {
        return new HandlerMethod(controller, controller.getClass().getMethod(methodName));
    }

    private static Set<String> resolvedPaths(Object controller, String methodName) throws NoSuchMethodException {
        return new HashSet<>(DataPartitionHeaderOperationCustomizer.resolveHandlerPaths(handler(controller, methodName)));
    }

    @RequestMapping("/public-api")
    interface PublicApiContract {
    }

    static class InterfaceMappedController implements PublicApiContract {
        @GetMapping("/ping")
        public void ping() {
        }
    }

    @RequestMapping("/api/")
    static class TrailingSlashController {
        @GetMapping("items")
        public void items() {
        }
    }

    @RequestMapping("api")
    static class RelativeClassPathController {
        @GetMapping
        public void root() {
        }
    }

    static class UnmappedController {
        @GetMapping
        public void root() {
        }

        @GetMapping("relative")
        public void relative() {
        }
    }
}
