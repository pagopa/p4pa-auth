package it.gov.pagopa.payhub.auth.connector.organization.config;

import it.gov.pagopa.payhub.auth.config.json.JsonConfig;
import it.gov.pagopa.payhub.auth.connector.BaseApiHolderTest;
import it.gov.pagopa.pu.organization.dto.generated.OrganizationUpdateDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrganizationApiHolderTest extends BaseApiHolderTest {
    private OrganizationApisHolder apisHolder;
    private OrganizationApiClientConfig apiClientConfig;

    @BeforeEach
    void setUp() {
        apiClientConfig = OrganizationApiClientConfig.builder()
                .baseUrl("http://example.com")
                .printBodyWhenError(true)
                .maxAttempts(3)
                .build();
        apisHolder = new OrganizationApisHolder(apiClientConfig, restClientBuilder, new JsonConfig().objectMapperJackson3());

        verifyApplicationNameConfiguration(apisHolder.getOrganizationSearchControllerApi(null));
    }

    @Test
    void testRetryConfiguration() {
        assertRetry(apiClientConfig,
                accessToken -> apisHolder.getOrganizationSearchControllerApi(accessToken)
                        .crudOrganizationsFindByIpaCode("IPACODE")
        );
    }

    @Test
    void testClientErrorHandling() {
        assertClientErrorTranscodedWithoutRetry(accessToken -> apisHolder.getOrganizationSearchControllerApi(accessToken)
                .crudOrganizationsFindByIpaCode("IPACODE"));
    }

    @Test
    void whenGetOrganizationSearchControllerApiThenAuthenticationShouldBeSetInThreadSafeMode() throws InterruptedException {
        assertAuthenticationShouldBeSetInThreadSafeMode(
                accessToken -> apisHolder.getOrganizationSearchControllerApi(accessToken)
                        .crudOrganizationsFindByIpaCode("IPACODE"),
                apisHolder::unload);
    }

    @Test
    void whenGetAuthnApiThenAuthenticationShouldBeSetInThreadSafeMode() throws InterruptedException {
        assertAuthenticationShouldBeSetInThreadSafeMode(
                accessToken -> apisHolder.getBrokerEntityControllerApi(accessToken)
                        .crudGetBroker("BROKERID"),
                apisHolder::unload);
    }

    @Test
    void whenGetOrganizationApiThenAuthenticationShouldBeSetInThreadSafeMode() throws InterruptedException {
        assertAuthenticationShouldBeSetInThreadSafeMode(
                accessToken ->{
                    apisHolder.getOrganizationApi(accessToken)
                            .updateOrganization(new OrganizationUpdateDTO());
                    return "";
                },
                apisHolder::unload);
    }

}