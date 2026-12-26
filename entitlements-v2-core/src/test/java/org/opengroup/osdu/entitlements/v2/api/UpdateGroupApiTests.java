package org.opengroup.osdu.entitlements.v2.api;

import tools.jackson.databind.ObjectMapper;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.opengroup.osdu.core.common.logging.JaxRsDpsLog;
import org.opengroup.osdu.core.common.model.http.AppException;
import org.opengroup.osdu.core.common.model.http.DpsHeaders;
import org.opengroup.osdu.core.common.model.http.RequestInfo;
import org.opengroup.osdu.core.common.model.tenant.TenantInfo;
import org.opengroup.osdu.core.common.provider.interfaces.ITenantFactory;
import org.opengroup.osdu.entitlements.v2.auth.AuthorizationService;
import org.opengroup.osdu.entitlements.v2.model.updategroup.UpdateGroupOperation;
import org.opengroup.osdu.entitlements.v2.model.updategroup.UpdateGroupResponseDto;
import org.opengroup.osdu.entitlements.v2.model.updategroup.UpdateGroupServiceDto;
import org.opengroup.osdu.entitlements.v2.service.UpdateGroupService;
import org.opengroup.osdu.entitlements.v2.util.RequestInfoUtilService;
import org.opengroup.osdu.entitlements.v2.validation.PartitionHeaderValidationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@WebMvcTest(controllers = UpdateGroupApi.class)
@ComponentScan("org.opengroup.osdu.entitlements.v2")
public class UpdateGroupApiTests {

    private static final String INVALID_OPERATION_COUNT_MESSAGE =
            "Invalid number of operation provided, only rename and appIds update are allowed.";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private UpdateGroupService service; //service used by api controller
    @MockitoBean
    private JaxRsDpsLog logger;
    @MockitoBean
    private ITenantFactory tenantFactory;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private AuthorizationService authService;

    @Before
    public void setup() {
        final TenantInfo tenantInfo = new TenantInfo();
        tenantInfo.setDataPartitionId("common");
        tenantInfo.setServiceAccount("a@desid.com");
        when(tenantFactory.listTenantInfo()).thenReturn(Collections.singletonList(tenantInfo));
        when(tenantFactory.getTenantInfo("common")).thenReturn(tenantInfo);
        when(authService.isCurrentUserAuthorized(any(), any(String[].class))).thenReturn(true);
    }

    @Test
    public void shouldThrowBadRequestWhenOperationTypeIsWrong() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        String newGroupEmail = "users.test";
        List<UpdateGroupOperation> request = getRequestBody("invalidOp", "/name", newGroupEmail);
        performRequest(request, groupEmail).andExpect(status().isBadRequest());
    }

    @Test
    public void shouldThrowBadRequestWhenPathValueIsWrong() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        String newGroupEmail = "users.test";
        List<UpdateGroupOperation> request = getRequestBody("replace", "/invalidPath", newGroupEmail);
        performRequest(request, groupEmail).andExpect(status().isBadRequest());
    }

    @Test
    public void shouldThrowBadRequestWhenValueListIsEmpty() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        List<UpdateGroupOperation> request = getRequestBody("replace", "/invalidPath");
        performRequest(request, groupEmail).andExpect(status().isBadRequest());
    }

    @Test
    public void shouldUpdateAppIdsMatchExpectedHttpRequest() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        List<UpdateGroupOperation> request = getRequestBody("replace", "/appIds", "app1", "app2");
        performRequest(request, groupEmail).andExpect(status().isOk());
    }

    @Test
    public void should_matchExpectedHttpRequest() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        String newGroupEmail = "users.test";
        List<UpdateGroupOperation> request = getRequestBody("replace", "/name", newGroupEmail);
        performRequest(request, groupEmail).andExpect(status().isOk());
    }

    @Test
    public void should_returnCorrectResponseContent() throws Exception {
        String groupName = "users.common.test";
        String partitionDomain = "common.contoso.com";
        String groupEmail = String.format("%s@%s", groupName, partitionDomain);
        String newGroupName = "users.test";
        String newGroupEmail = String.format("%s@%s", newGroupName, partitionDomain);
        UpdateGroupResponseDto response = new UpdateGroupResponseDto(newGroupName, newGroupEmail, Collections.EMPTY_LIST);
        when(service.updateGroup(any())).thenReturn(response);
        List<UpdateGroupOperation> request = getRequestBody("replace", "/name", newGroupEmail);
        String result = performRequest(request, groupEmail)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(result).isEqualToIgnoringWhitespace(objectMapper.writeValueAsString(response));
    }

    @Test
    public void should_validateGroupEmailParameter() throws Exception {
        String groupEmail = "users.common.test.com";
        String newGroupName = "users.test";
        List<UpdateGroupOperation> request = getRequestBody("replace", "/name", newGroupName);
        performRequest(request, groupEmail).andExpect(status().isBadRequest());
    }

    @Test
    public void should_validateRenameValue() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        List<UpdateGroupOperation> request = getRequestBody("replace", "/name", "name1", "name2");
        performRequest(request, groupEmail).andExpect(status().isBadRequest());
    }

    @Test
    public void shouldThrowBadRequestWhenOperationElementIsNull() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        performRequestRaw("[null]", groupEmail).andExpect(status().isBadRequest());
    }

    @Test
    public void should_callService_withExpectedInputs() throws Exception {
        String groupEmail = "users.COMMON.test@common.contoso.com";
        String newGroupName = "users.TEST";
        ArgumentCaptor<UpdateGroupServiceDto> captor = ArgumentCaptor.forClass(UpdateGroupServiceDto.class);
        List<UpdateGroupOperation> request = getRequestBody("replace", "/name", newGroupName);
        performRequest(request, groupEmail).andExpect(status().isOk());
        verify(service, times(1)).updateGroup(captor.capture());
        assertThat(captor.getValue().getExistingGroupEmail()).isEqualTo("users.common.test@common.contoso.com");
        assertThat(captor.getValue().getRenameOperation().getValue().get(0)).isEqualTo("users.TEST");
        assertThat(captor.getValue().getPartitionId()).isEqualTo("common");
    }

    @Test
    public void shouldThrowBadRequestWhenOperationListIsEmpty() throws Exception {
        String groupEmail = "users.common.test@common.contoso.com";
        performRequestRaw("[]", groupEmail)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_OPERATION_COUNT_MESSAGE));
        verifyNoInteractions(service);
    }

    // Bean validation rejects these bodies before the controller runs, so the controller's own
    // request-body guard is exercised by invoking it directly.
    @Test
    public void shouldRejectNullRequestBodyWhenInvokedDirectly() {
        AppException exception = assertThrows(AppException.class,
                () -> directlyInvokedApi().updateGroup("users.common.test@common.contoso.com", null));

        assertEquals(400, exception.getError().getCode());
        assertEquals(INVALID_OPERATION_COUNT_MESSAGE, exception.getError().getMessage());
        verifyNoInteractions(service);
    }

    @Test
    public void shouldRejectIncompleteOperationsWhenInvokedDirectly() {
        List<UpdateGroupOperation> nullOperation = new ArrayList<>();
        nullOperation.add(null);
        List<UpdateGroupOperation> missingPath = List.of(UpdateGroupOperation.builder()
                .operation("replace").value(List.of("users.test")).build());
        List<UpdateGroupOperation> missingValue = List.of(UpdateGroupOperation.builder()
                .operation("replace").path("/name").build());

        for (List<UpdateGroupOperation> request : List.of(nullOperation, missingPath, missingValue)) {
            AppException exception = assertThrows(AppException.class,
                    () -> directlyInvokedApi().updateGroup("users.common.test@common.contoso.com", request));
            assertEquals(400, exception.getError().getCode());
            assertEquals("Invalid update group operation provided.", exception.getError().getMessage());
        }
        verifyNoInteractions(service);
    }

    private UpdateGroupApi directlyInvokedApi() {
        return new UpdateGroupApi(mock(RequestInfo.class), service,
                mock(PartitionHeaderValidationService.class), mock(RequestInfoUtilService.class));
    }

    private ResultActions performRequest(List<UpdateGroupOperation> updateGroupRequest, String groupEmail) throws Exception {
        return performRequestRaw(objectMapper.writeValueAsString(updateGroupRequest), groupEmail);
    }

    private ResultActions performRequestRaw(String body, String groupEmail) throws Exception {
        return mockMvc.perform(patch("/groups/{group_email}", groupEmail)
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF8")
                .header(DpsHeaders.AUTHORIZATION, "Bearer token")
                .header(DpsHeaders.DATA_PARTITION_ID, "common")
                .header(DpsHeaders.USER_ID,"a@b.com")
                .content(body));
    }

    private List<UpdateGroupOperation> getRequestBody(String operation, String path, String... value) {
        List<UpdateGroupOperation> request = new ArrayList<>();
        List<String> operationValue = new ArrayList<>();
        for (String v : value) {
            operationValue.add(v);
        }

        UpdateGroupOperation updateGroupOperation = UpdateGroupOperation.builder()
                .operation(operation)
                .path(path)
                .value(operationValue)
                .build();
        request.add(updateGroupOperation);

        return request;
    }
}
