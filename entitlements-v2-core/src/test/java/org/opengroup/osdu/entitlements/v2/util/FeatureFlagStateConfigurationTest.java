package org.opengroup.osdu.entitlements.v2.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.opengroup.osdu.core.common.feature.PartitionFeatureFlagImpl.FF_SOURCE_DATA_PARTITION;

import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.opengroup.osdu.core.common.model.info.FeatureFlagStateResolver;
import org.opengroup.osdu.core.common.model.info.FeatureFlagStateResolver.FeatureFlagState;
import org.opengroup.osdu.core.common.model.tenant.TenantInfo;
import org.opengroup.osdu.core.common.multitenancy.ITenantInfoService;
import org.opengroup.osdu.entitlements.v2.service.featureflag.PartitionFeatureFlagService;

@RunWith(MockitoJUnitRunner.class)
public class FeatureFlagStateConfigurationTest {

    private static final String DISABLE_DATA_ROOT_GROUP_HIERARCHY = "disable-data-root-group-hierarchy";
    private static final String GROUP_SIZE_LIMIT_ENABLED = "group-size-limit-enabled";

    @Mock
    private ITenantInfoService tenantInfoService;

    @Mock
    private PartitionFeatureFlagService partitionFeatureFlagService;

    @InjectMocks
    private FeatureFlagStateConfiguration sut;

    @Test
    public void disableDataRootGroupHierarchyResolverReportsFlagStatePerPartition() {
        when(tenantInfoService.getAllTenantInfos()).thenReturn(List.of(tenant("dp1"), tenant("dp2")));
        when(partitionFeatureFlagService.getFeature(DISABLE_DATA_ROOT_GROUP_HIERARCHY, "dp1")).thenReturn(true);
        when(partitionFeatureFlagService.getFeature(DISABLE_DATA_ROOT_GROUP_HIERARCHY, "dp2")).thenReturn(false);

        List<FeatureFlagState> states = sut.disableDataRootGroupHierarchyFFResolver().retrieveStates();

        assertEquals(List.of(
                state(DISABLE_DATA_ROOT_GROUP_HIERARCHY, "dp1", true),
                state(DISABLE_DATA_ROOT_GROUP_HIERARCHY, "dp2", false)), states);
    }

    @Test
    public void groupSizeLimitResolverReportsFlagStatePerPartition() {
        when(tenantInfoService.getAllTenantInfos()).thenReturn(List.of(tenant("dp1"), tenant("dp2")));
        when(partitionFeatureFlagService.getFeature(GROUP_SIZE_LIMIT_ENABLED, "dp1")).thenReturn(false);
        when(partitionFeatureFlagService.getFeature(GROUP_SIZE_LIMIT_ENABLED, "dp2")).thenReturn(true);

        List<FeatureFlagState> states = sut.groupSizeLimitEnabledFFResolver().retrieveStates();

        assertEquals(List.of(
                state(GROUP_SIZE_LIMIT_ENABLED, "dp1", false),
                state(GROUP_SIZE_LIMIT_ENABLED, "dp2", true)), states);
    }

    @Test
    public void resolverDefersPartitionLookupUntilStatesAreRetrieved() {
        FeatureFlagStateResolver resolver = sut.groupSizeLimitEnabledFFResolver();

        verifyNoInteractions(tenantInfoService, partitionFeatureFlagService);

        when(tenantInfoService.getAllTenantInfos()).thenReturn(Collections.emptyList());
        assertTrue(resolver.retrieveStates().isEmpty());
        verifyNoInteractions(partitionFeatureFlagService);
    }

    private static TenantInfo tenant(String name) {
        TenantInfo tenantInfo = new TenantInfo();
        tenantInfo.setName(name);
        tenantInfo.setDataPartitionId(name);
        return tenantInfo;
    }

    private static FeatureFlagState state(String name, String partition, boolean enabled) {
        return FeatureFlagState.builder()
                .name(name)
                .partition(partition)
                .source(FF_SOURCE_DATA_PARTITION)
                .enabled(enabled)
                .build();
    }
}
