package org.opengroup.osdu.entitlements.v2.di;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.opengroup.osdu.core.common.model.http.DpsHeaders;
import org.opengroup.osdu.core.common.model.tenant.TenantInfo;
import org.opengroup.osdu.core.common.provider.interfaces.ITenantFactory;

@RunWith(MockitoJUnitRunner.class)
public class TenantInfoServiceTest {

    @Mock
    private ITenantFactory tenantFactory;

    @Mock
    private DpsHeaders headers;

    @InjectMocks
    private TenantInfoService sut;

    @Test
    public void getTenantInfoResolvesTenantOfRequestPartition() {
        TenantInfo tenantInfo = tenant("dp1");
        when(headers.getPartitionId()).thenReturn("dp1");
        when(tenantFactory.getTenantInfo("dp1")).thenReturn(tenantInfo);

        assertSame(tenantInfo, sut.getTenantInfo());
    }

    @Test
    public void getAllTenantInfosReturnsEveryKnownTenant() {
        TenantInfo first = tenant("dp1");
        TenantInfo second = tenant("dp2");
        when(tenantFactory.listTenantInfo()).thenReturn(List.of(first, second));

        assertEquals(List.of(first, second), sut.getAllTenantInfos());
    }

    @Test
    public void getAllTenantInfosReturnsEmptyListWhenNoTenantsAreRegistered() {
        when(tenantFactory.listTenantInfo()).thenReturn(Collections.emptyList());

        assertTrue(sut.getAllTenantInfos().isEmpty());
    }

    private static TenantInfo tenant(String partitionId) {
        TenantInfo tenantInfo = new TenantInfo();
        tenantInfo.setName(partitionId);
        tenantInfo.setDataPartitionId(partitionId);
        return tenantInfo;
    }
}
