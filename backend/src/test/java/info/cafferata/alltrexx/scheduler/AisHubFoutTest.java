package info.cafferata.alltrexx.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AisHubFoutTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "null", value = {
        "[{\"ERROR\":true,\"ERROR_MESSAGE\":\"Blocked account!\"}] | fout: Blocked account!",
        "[{\"ERROR\":true}] | fout: onbekend",
        "[{\"ERROR\":false}] | onverwachte respons",
        "[] | onverwachte respons",
        "{} | onverwachte respons",
        "[{\"ERROR\":false},[]] | null",
    })
    void leestDeFoutmelding(String json, String verwacht) throws Exception {
        assertThat(AisHubScheduler.fout(new ObjectMapper().readTree(json))).isEqualTo(verwacht);
    }
}
