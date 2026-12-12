package org.opengroup.osdu.entitlements.v2.errors;

import org.apache.http.HttpStatus;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.opengroup.osdu.core.common.logging.JaxRsDpsLog;
import org.opengroup.osdu.core.common.model.http.AppError;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.Mockito.mock;

@RunWith(MockitoJUnitRunner.class)
public class SpringExceptionMapperTest {

    @InjectMocks
    private SpringExceptionMapper springExceptionMapper;

    @Mock
    private JaxRsDpsLog log;

    @Test
    public void should_returnNullResponse_when_BrokenPipeIOExceptionIsCaptured() {
        IOException ioException = new IOException("Broken pipe");

        ResponseEntity response = springExceptionMapper.handleIOException(ioException);

        Assert.assertNull(response);
    }

    @Test
    public void should_returnServiceUnavailable_when_IOExceptionIsCaptured() {
        IOException ioException = new IOException("Not broken yet");

        ResponseEntity response = springExceptionMapper.handleIOException(ioException);

        Assert.assertEquals(HttpStatus.SC_SERVICE_UNAVAILABLE, response.getStatusCode().value());
    }

    @Test
    public void should_returnBadRequest_when_HttpMessageNotReadableExceptionIsCaptured() {
        HttpMessageNotReadableException exception = new HttpMessageNotReadableException(
                "Failed to read request",
                new MockHttpInputMessage("".getBytes(StandardCharsets.UTF_8)));

        ResponseEntity<Object> response = springExceptionMapper.handleHttpMessageNotReadable(
                exception, new HttpHeaders(), org.springframework.http.HttpStatus.BAD_REQUEST, mock(WebRequest.class));

        Assert.assertEquals(HttpStatus.SC_BAD_REQUEST, response.getStatusCode().value());
        Assert.assertTrue(response.getBody() instanceof AppError);
    }

    @Test
    public void should_returnBadRequest_when_TypeMismatchExceptionIsCaptured() {
        TypeMismatchException exception = new TypeMismatchException("not-a-number", Integer.class);

        ResponseEntity<Object> response = springExceptionMapper.handleTypeMismatch(
                exception, new HttpHeaders(), org.springframework.http.HttpStatus.BAD_REQUEST, mock(WebRequest.class));

        Assert.assertEquals(HttpStatus.SC_BAD_REQUEST, response.getStatusCode().value());
        Assert.assertTrue(response.getBody() instanceof AppError);
    }

    @Test
    public void should_returnAppError_when_methodNotSupported() {
        HttpRequestMethodNotSupportedException exception =
                new HttpRequestMethodNotSupportedException(HttpMethod.PUT.name());

        ResponseEntity<Object> response = springExceptionMapper.handleExceptionInternal(
                exception, null, new HttpHeaders(),
                org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED, mock(WebRequest.class));

        Assert.assertEquals(HttpStatus.SC_METHOD_NOT_ALLOWED, response.getStatusCode().value());
        Assert.assertTrue(response.getBody() instanceof AppError);
        AppError error = (AppError) response.getBody();
        Assert.assertEquals(HttpStatus.SC_METHOD_NOT_ALLOWED, error.getCode());
        Assert.assertEquals("Method Not Allowed", error.getReason());
    }

    @Test
    public void should_returnAppError_when_mediaTypeNotSupported() {
        HttpMediaTypeNotSupportedException exception =
                new HttpMediaTypeNotSupportedException(MediaType.TEXT_PLAIN, List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<Object> response = springExceptionMapper.handleExceptionInternal(
                exception, null, new HttpHeaders(),
                org.springframework.http.HttpStatus.UNSUPPORTED_MEDIA_TYPE, mock(WebRequest.class));

        Assert.assertEquals(HttpStatus.SC_UNSUPPORTED_MEDIA_TYPE, response.getStatusCode().value());
        Assert.assertTrue(response.getBody() instanceof AppError);
        AppError error = (AppError) response.getBody();
        Assert.assertEquals(HttpStatus.SC_UNSUPPORTED_MEDIA_TYPE, error.getCode());
        Assert.assertEquals("Unsupported Media Type", error.getReason());
    }

    @Test
    public void should_returnNullResponse_when_servletResponseIsAlreadyCommitted() {
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        servletResponse.setCommitted(true);
        WebRequest request = new ServletWebRequest(new MockHttpServletRequest(), servletResponse);

        ResponseEntity<Object> response = springExceptionMapper.handleExceptionInternal(
                new HttpRequestMethodNotSupportedException(HttpMethod.PUT.name()), null, new HttpHeaders(),
                org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED, request);

        Assert.assertNull(response);
    }

    @Test
    public void should_returnAppError_when_servletResponseIsNotCommitted() {
        WebRequest request = new ServletWebRequest(new MockHttpServletRequest(), new MockHttpServletResponse());

        ResponseEntity<Object> response = springExceptionMapper.handleExceptionInternal(
                new HttpRequestMethodNotSupportedException(HttpMethod.PUT.name()), null, new HttpHeaders(),
                org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED, request);

        Assert.assertEquals(HttpStatus.SC_METHOD_NOT_ALLOWED, response.getStatusCode().value());
        AppError error = (AppError) response.getBody();
        Assert.assertEquals(HttpStatus.SC_METHOD_NOT_ALLOWED, error.getCode());
        Assert.assertEquals("Method Not Allowed", error.getReason());
    }

    @Test
    public void should_returnAppError_when_servletRequestHasNoResponse() {
        WebRequest request = new ServletWebRequest(new MockHttpServletRequest());
        HttpMediaTypeNotAcceptableException exception =
                new HttpMediaTypeNotAcceptableException(List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<Object> response = springExceptionMapper.handleExceptionInternal(
                exception, null, new HttpHeaders(), org.springframework.http.HttpStatus.NOT_ACCEPTABLE, request);

        Assert.assertEquals(HttpStatus.SC_NOT_ACCEPTABLE, response.getStatusCode().value());
        AppError error = (AppError) response.getBody();
        Assert.assertEquals("Not Acceptable", error.getReason());
        Assert.assertEquals(exception.getMessage(), error.getMessage());
    }

    @Test
    public void should_useReasonPhraseAsMessage_when_exceptionHasNoMessage() {
        ResponseEntity<Object> response = springExceptionMapper.handleExceptionInternal(
                new IllegalStateException(), null, new HttpHeaders(),
                org.springframework.http.HttpStatus.NOT_ACCEPTABLE, mock(WebRequest.class));

        AppError error = (AppError) response.getBody();
        Assert.assertEquals(HttpStatus.SC_NOT_ACCEPTABLE, error.getCode());
        Assert.assertEquals("Not Acceptable", error.getReason());
        Assert.assertEquals("Not Acceptable", error.getMessage());
    }

    @Test
    public void should_returnForbidden_when_AccessDeniedExceptionIsCaptured() {
        ResponseEntity<Object> response = springExceptionMapper.handleAccessDeniedException(
                new AccessDeniedException("Access Denied"), mock(WebRequest.class));

        Assert.assertEquals(HttpStatus.SC_FORBIDDEN, response.getStatusCode().value());
        AppError error = (AppError) response.getBody();
        Assert.assertEquals(HttpStatus.SC_FORBIDDEN, error.getCode());
        Assert.assertEquals("Forbidden", error.getReason());
        Assert.assertEquals("Access Denied", error.getMessage());
    }
}
