package it.gov.pagopa.payhub.auth.config.rest;

import it.gov.pagopa.payhub.auth.config.json.JsonConfig;
import it.gov.pagopa.payhub.auth.exception.common.*;
import it.gov.pagopa.payhub.dto.generated.AuthErrorDTO;
import it.gov.pagopa.payhub.dto.generated.AuthErrorDTO.ErrorEnum;
import it.gov.pagopa.payhub.dto.generated.ErrorFieldDTO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

class HttpClientErrorJsonBodyHandlerTest {

  private final JsonMapper jsonMapper = new JsonConfig().objectMapperJackson3();

  HttpClientErrorJsonBodyHandlerTest() throws URISyntaxException {
  }

  private HttpClientErrorJsonBodyHandler<AuthErrorDTO> buildHttpClientErrorHandler() {
    return new HttpClientErrorJsonBodyHandler<>(jsonMapper, "APPNAME",
      AuthErrorDTO.class, e -> new PuErrorDTO(e.getError().getValue(), e.getCode(), e.getErrorDescription(), e.getFields()));
  }

  private final URI url = new URI("http://www.sample.com");
  private final MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, url);
  private final AuthErrorDTO expectedErrorDTO = new AuthErrorDTO(ErrorEnum.INVALID_REQUEST, "BADREQUEST", "MESSAGE", List.of(new ErrorFieldDTO("FIELD", "FIELDERRORCODE", "FIELDERRORMESSAGE")), "TRACEID");
  private final byte[] expectedErrorBytes = jsonMapper.writeValueAsBytes(expectedErrorDTO);

  @ParameterizedTest
  @EnumSource(HttpStatus.class)
  void testHandledStatus(HttpStatus httpStatus) {
    boolean expected = httpStatus.is4xxClientError() && httpStatus != HttpStatus.TOO_MANY_REQUESTS;

    Assertions.assertEquals(expected, HttpClientErrorJsonBodyHandler.HANDLED_STATUS.test(httpStatus));
  }

  @Test
  void testNoBodyException() {
    // Given
    HttpClientErrorJsonBodyHandler<AuthErrorDTO> httpClientHandler = buildHttpClientErrorHandler();
    try (MockClientHttpResponse response = new MockClientHttpResponse(new byte[0], HttpStatus.BAD_REQUEST)) {

      // When
      RestInvokeInvalidValueException result = Assertions.assertThrows(RestInvokeInvalidValueException.class, () -> httpClientHandler.handle(request, response));

      // Then
      Assertions.assertEquals(HttpStatus.BAD_REQUEST, result.getHttpStatus());
      Assertions.assertEquals("APPNAME", result.getApplicationName());
      Assertions.assertNull(result.getCategory());
      Assertions.assertEquals("APPNAME_BAD_REQUEST", result.getCode());
      Assertions.assertEquals("400 Bad Request", result.getMessage());
      Assertions.assertNull(result.getFields());
      Assertions.assertEquals("", result.getBody());
    }
  }


  @Test
  void testBodyException() {
    // Given
    HttpClientErrorJsonBodyHandler<AuthErrorDTO> httpClientHandler = buildHttpClientErrorHandler();
    try (MockClientHttpResponse response = new MockClientHttpResponse(expectedErrorBytes, HttpStatus.BAD_REQUEST)) {

      // When
      RestInvokeInvalidValueException result = Assertions.assertThrows(RestInvokeInvalidValueException.class, () -> httpClientHandler.handle(request, response));

      // Then
      Assertions.assertEquals(HttpStatus.BAD_REQUEST, result.getHttpStatus());
      Assertions.assertEquals("APPNAME", result.getApplicationName());
      Assertions.assertEquals(expectedErrorDTO.getError().getValue(), result.getCategory());
      Assertions.assertEquals(expectedErrorDTO.getCode(), result.getCode());
      Assertions.assertEquals(expectedErrorDTO.getErrorDescription(), result.getMessage());
      Assertions.assertEquals(expectedErrorDTO.getFields(), result.getFields());
    }
  }

  @Test
  void testBodyExceptionWithCodeAndMessageFunctions() {
    // Given
    HttpClientErrorJsonBodyHandler<AuthErrorDTO> httpClientHandler = new HttpClientErrorJsonBodyHandler<>(jsonMapper, "APPNAME",
      AuthErrorDTO.class, AuthErrorDTO::getCode, AuthErrorDTO::getErrorDescription);
    try (MockClientHttpResponse response = new MockClientHttpResponse(expectedErrorBytes, HttpStatus.BAD_REQUEST)) {

      // When
      RestInvokeInvalidValueException result = Assertions.assertThrows(RestInvokeInvalidValueException.class, () -> httpClientHandler.handle(request, response));

      // Then
      Assertions.assertEquals(HttpStatus.BAD_REQUEST, result.getHttpStatus());
      Assertions.assertEquals("APPNAME", result.getApplicationName());
      Assertions.assertNull(result.getCategory());
      Assertions.assertEquals(expectedErrorDTO.getCode(), result.getCode());
      Assertions.assertEquals(expectedErrorDTO.getErrorDescription(), result.getMessage());
    }
  }

  @Test
  void testStatusOnly() {
    // Given
    HttpClientErrorJsonBodyHandler<Void> httpClientHandler = HttpClientErrorJsonBodyHandler.statusOnly("APPNAME");
    try (MockClientHttpResponse response = new MockClientHttpResponse("NOTJSON".getBytes(), HttpStatus.NOT_FOUND)) {

      // When
      RestInvokeNotFoundException result = Assertions.assertThrows(RestInvokeNotFoundException.class, () -> httpClientHandler.handle(request, response));

      // Then
      Assertions.assertEquals(HttpStatus.NOT_FOUND, result.getHttpStatus());
      Assertions.assertEquals("APPNAME", result.getApplicationName());
      Assertions.assertEquals("APPNAME_NOT_FOUND", result.getCode());
      Assertions.assertEquals("404 Not Found", result.getMessage());
      Assertions.assertEquals("NOTJSON", result.getBody());
    }
  }

  @Test
  void testNoJsonBodyException() {
    // Given
    HttpClientErrorJsonBodyHandler<AuthErrorDTO> httpClientHandler = buildHttpClientErrorHandler();
    try (MockClientHttpResponse response = new MockClientHttpResponse("INVALIDJSON".getBytes(), HttpStatus.BAD_REQUEST)) {

      // When
      HttpClientErrorException result = Assertions.assertThrows(HttpClientErrorException.class, () -> httpClientHandler.handle(request, response));

      // Then
      Assertions.assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
      Assertions.assertEquals("INVALIDJSON", result.getResponseBodyAsString());
    }
  }

  private final Map<HttpStatus, Class<? extends BaseBusinessException>> httpStatus2ExpectedException = Map.of(
    HttpStatus.CONFLICT, RestInvokeConflictException.class,
    HttpStatus.FORBIDDEN, RestInvokeForbiddenException.class,
    HttpStatus.UNAUTHORIZED, RestInvokeNotAuthorizedException.class,
    HttpStatus.NOT_FOUND, RestInvokeNotFoundException.class
  );

  @Test
  void testBuildDefaultHttpClientExceptionTranscoder(){
    BiFunction<HttpClientErrorJsonBodyHandler.HttpErrorResponse, AuthErrorDTO, RuntimeException> httpErrorTranscoder = HttpClientErrorJsonBodyHandler.buildDefaultHttpClientExceptionTranscoder("TEST", AuthErrorDTO::getCode, AuthErrorDTO::getErrorDescription);
    AuthErrorDTO errorDTO = new AuthErrorDTO(ErrorEnum.INVALID_REQUEST, "BAD_REQUEST", "MESSAGE", null, null);

    for (HttpStatus httpStatus : HttpStatus.values()) {
      RuntimeException result = httpErrorTranscoder
        .apply(new HttpClientErrorJsonBodyHandler.HttpErrorResponse(httpStatus, httpStatus.getReasonPhrase(), ""), errorDTO);

      Assertions.assertInstanceOf(BaseBusinessException.class, result);
      Assertions.assertSame(errorDTO.getCode(), ((BaseBusinessException)result).getCode());
      Assertions.assertSame(errorDTO.getErrorDescription(), result.getMessage());

      Assertions.assertInstanceOf(RestInvokeException.class, result);
      RestInvokeException resultRestInvokeException = (RestInvokeException)result;
      Assertions.assertEquals("TEST", resultRestInvokeException.getApplicationName());
      Assertions.assertEquals(httpStatus, resultRestInvokeException.getHttpStatus());
      Assertions.assertNull(resultRestInvokeException.getCategory());

      Class<? extends BaseBusinessException> expectedException = httpStatus2ExpectedException.getOrDefault(httpStatus, InvalidValueException.class);
      Assertions.assertInstanceOf(expectedException, result);
    }
  }

  @Test
  void testBuildDefaultHttpClientExceptionTranscoder_noErrorCodeFunction(){
    BiFunction<HttpClientErrorJsonBodyHandler.HttpErrorResponse, AuthErrorDTO, RuntimeException> httpErrorTranscoder = HttpClientErrorJsonBodyHandler.buildDefaultHttpClientExceptionTranscoder("TEST", null, AuthErrorDTO::getErrorDescription);
    AuthErrorDTO errorDTO = new AuthErrorDTO(ErrorEnum.INVALID_REQUEST, "BAD_REQUEST", "MESSAGE", null, null);

    for (HttpStatus httpStatus : HttpStatus.values()) {
      RuntimeException result = httpErrorTranscoder
        .apply(new HttpClientErrorJsonBodyHandler.HttpErrorResponse(httpStatus, httpStatus.getReasonPhrase(), ""), errorDTO);

      Assertions.assertInstanceOf(BaseBusinessException.class, result);
      Assertions.assertEquals(
        "TEST_" + httpStatus.name(),
        ((BaseBusinessException)result).getCode());
      Assertions.assertSame(errorDTO.getErrorDescription(), result.getMessage());

      Class<? extends BaseBusinessException> expectedException = httpStatus2ExpectedException.getOrDefault(httpStatus, InvalidValueException.class);
      Assertions.assertInstanceOf(expectedException, result);
    }
  }
}
