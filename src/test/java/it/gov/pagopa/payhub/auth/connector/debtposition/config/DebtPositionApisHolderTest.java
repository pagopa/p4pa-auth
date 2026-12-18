package it.gov.pagopa.payhub.auth.connector.debtposition.config;

import it.gov.pagopa.payhub.auth.config.json.JsonConfig;
import it.gov.pagopa.payhub.auth.connector.BaseApiHolderTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

class DebtPositionApisHolderTest extends BaseApiHolderTest {

    private DebtPositionApisHolder apisHolder;
    private DebtPositionApiClientConfig apiClientConfig;

    @BeforeEach
    void setUp() {
        apiClientConfig = DebtPositionApiClientConfig.builder()
                .baseUrl("http://example.com")
                .printBodyWhenError(true)
                .maxAttempts(3)
                .build();

        apisHolder = new DebtPositionApisHolder(apiClientConfig, restClientBuilder, new JsonConfig().objectMapperJackson3());

        verifyApplicationNameConfiguration(apisHolder.getDebtPositionTypeOrgOperatorsApi(null));
    }

    @Test
    void testRetryConfiguration() {
        assertRetry(apiClientConfig,
                accessToken -> apisHolder.getDebtPositionTypeOrgOperatorsApi(accessToken)
                        .deleteOperators(1L, Set.of("operatorExternalUserId"))
        );
    }

    @Test
    void testClientErrorHandling() {
        assertClientErrorTranscodedWithoutRetry(accessToken -> apisHolder.getDebtPositionTypeOrgOperatorsApi(accessToken)
                .deleteOperators(1L, Set.of("operatorExternalUserId")));
    }

    @Test
    void whenGetDebtPositionTypeOrgOperatorsApiThenAuthenticationShouldBeSetInThreadSafeMode() throws InterruptedException {
        assertAuthenticationShouldBeSetInThreadSafeMode(
                accessToken -> apisHolder.getDebtPositionTypeOrgOperatorsApi(accessToken)
                        .deleteOperators(1L, Set.of("operatorExternalUserId")),
                apisHolder::unload);
    }

}
