package info.cafferata.alltrexx.controller;

import info.cafferata.alltrexx.model.Melding;
import info.cafferata.alltrexx.repository.MeldingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Publieke endpoints: wat een onbekende niet voor elkaar mag krijgen. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MisbruikTest {

    @Autowired MockMvc mvc;
    @Autowired MeldingRepository meldingen;

    private ResultActions stuur(String pad, String ip, String json) throws Exception {
        return mvc.perform(post(pad).header("X-Real-IP", ip).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void niemandMaaktZichzelfBeheerder() throws Exception {
        stuur("/api/gebruikers/aanmelden", "203.0.113.1", "{\"externeId\":\"_abcdef123456\",\"beheerder\":true}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.beheerder").value(false))
            .andExpect(jsonPath("$.abonnement").value("FREE"));
        stuur("/api/gebruikers/aanmelden", "203.0.113.1", "{\"externeId\":5}").andExpect(status().isBadRequest());
    }

    @Test
    void aanmeldenIsGelimiteerd() throws Exception {
        for (int i = 0; i < 30; i++) stuur("/api/gebruikers/aanmelden", "203.0.113.2", "{\"externeId\":\"_limiet_test\"}").andExpect(status().isOk());
        stuur("/api/gebruikers/aanmelden", "203.0.113.2", "{\"externeId\":\"_limiet_test\"}").andExpect(status().isTooManyRequests());
    }

    @Test
    void ongeldigePositieGeeftEenNetteFout() throws Exception {
        for (String s : new String[]{"{\"token\":\"t1\",\"lat\":500,\"lon\":4}", "{\"token\":\"t1\",\"lat\":\"x\",\"lon\":4}", "{\"token\":\"t1\",\"lat\":52}"})
            stuur("/api/mobiel/positie", "203.0.113.3", s).andExpect(status().isBadRequest());
        stuur("/api/mobiel/positie", "203.0.113.3", "{\"token\":5,\"lat\":52,\"lon\":4}").andExpect(status().isUnauthorized());
        stuur("/api/mobiel/positie", "203.0.113.3", "{\"token\":\"onbekend\",\"lat\":52,\"lon\":4}").andExpect(status().isForbidden());
    }

    @Test
    void positiesPerTokenGelimiteerd() throws Exception {
        for (int i = 0; i < MobielController.POSITIES_PER_UUR; i++) stuur("/api/mobiel/positie", "203.0.113.4", "{\"token\":\"vol\",\"lat\":52,\"lon\":4}").andExpect(status().isForbidden());
        stuur("/api/mobiel/positie", "203.0.113.4", "{\"token\":\"vol\",\"lat\":52,\"lon\":4}").andExpect(status().isTooManyRequests());
    }

    @Test
    void eenBezoekerVerbergtGeenNaam() {
        for (int i = 0; i < 5; i++) meldingen.save(Melding.builder().trackerId(1L).ip("203.0.113.5").build());
        assertThat(meldingen.trackerIdsVanafDrempel(3)).isEmpty();
        for (int i = 6; i < 8; i++) meldingen.save(Melding.builder().trackerId(1L).ip("203.0.113." + i).build());
        assertThat(meldingen.trackerIdsVanafDrempel(3)).containsExactly(1L);
    }
}
