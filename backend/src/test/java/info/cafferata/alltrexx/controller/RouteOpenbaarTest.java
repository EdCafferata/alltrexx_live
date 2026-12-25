package info.cafferata.alltrexx.controller;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.model.TrackerType;
import info.cafferata.alltrexx.repository.PositieRepository;
import info.cafferata.alltrexx.repository.TrackerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Openbaar alleen de laatste 7 dagen van een route; ouder alleen met een sleutel (#49). */
@SpringBootTest(properties = "app.admin.api-key=test-beheer")
@AutoConfigureMockMvc
@Transactional
class RouteOpenbaarTest {

    @Autowired MockMvc mvc;
    @Autowired TrackerRepository trackers;
    @Autowired PositieRepository posities;

    private Tracker eigen;

    @BeforeEach
    void vul() {
        eigen = tracker("eigen");
        tracker("ander");
        for (int dagen : new int[]{1, 6, 8, 400}) {
            posities.saveAndFlush(Positie.builder().tracker(eigen).lat(52).lon(4)
                .tijdstip(LocalDateTime.now().minusDays(dagen)).build());
        }
    }

    private Tracker tracker(String naam) {
        return trackers.save(Tracker.builder().naam(naam).externeId("openbaar-" + naam)
            .token("token-" + naam).type(TrackerType.PERSON).actief(true).build());
    }

    private MockHttpServletRequestBuilder perUur() {
        return get("/api/kaart/route/" + eigen.getId()).param("uur", "87600");
    }

    private MockHttpServletRequestBuilder venster() {
        LocalDateTime nu = LocalDateTime.now();
        return get("/api/kaart/route/" + eigen.getId())
            .param("van", nu.minusYears(2).toString()).param("tot", nu.toString());
    }

    private void verwacht(MockHttpServletRequestBuilder verzoek, int aantal) throws Exception {
        mvc.perform(verzoek).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(aantal));
    }

    @Test
    void zonderSleutelAlleenDeLaatsteZevenDagen() throws Exception {
        verwacht(perUur(), 2);
        verwacht(venster(), 2);
    }

    @Test
    void vensterHelemaalInHetVerledenIsLeeg() throws Exception {
        LocalDateTime nu = LocalDateTime.now();
        verwacht(get("/api/kaart/route/" + eigen.getId())
            .param("van", nu.minusDays(500).toString()).param("tot", nu.minusDays(300).toString()), 0);
    }

    @Test
    void sleutelVanEenAnderOfFouteBeheersleutelHelptNiet() throws Exception {
        verwacht(perUur().header("X-Tracker-Token", "token-ander"), 2);
        verwacht(venster().header("X-Admin-Key", "fout"), 2);
    }

    @Test
    void eigenSleutelEnBeheersleutelGevenAlles() throws Exception {
        verwacht(perUur().header("X-Tracker-Token", "token-eigen"), 4);
        verwacht(venster().header("X-Tracker-Token", "token-eigen"), 4);
        verwacht(perUur().header("X-Admin-Key", "test-beheer"), 4);
    }
}
