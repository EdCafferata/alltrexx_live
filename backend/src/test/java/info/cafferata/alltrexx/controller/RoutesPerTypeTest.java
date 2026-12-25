package info.cafferata.alltrexx.controller;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.model.TrackerType;
import info.cafferata.alltrexx.repository.PositieRepository;
import info.cafferata.alltrexx.repository.TrackerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Alle routes van een type in een verzoek (#54). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoutesPerTypeTest {

    @Autowired MockMvc mvc;
    @Autowired TrackerRepository trackers;
    @Autowired PositieRepository posities;

    private Tracker tracker(String id, TrackerType type, boolean actief) {
        return trackers.save(Tracker.builder().naam(id).externeId(id).type(type).actief(actief).build());
    }

    private void positie(Tracker t, double lat, int urenGeleden) {
        posities.saveAndFlush(Positie.builder().tracker(t).lat(lat).lon(4)
            .tijdstip(LocalDateTime.now().minusHours(urenGeleden)).build());
    }

    @Test
    void geeftAlleenActieveTrackersVanHetTypeOpTijd() throws Exception {
        Tracker a = tracker("routes-a", TrackerType.BOAT, true);
        Tracker b = tracker("routes-b", TrackerType.BOAT, true);
        Tracker uit = tracker("routes-uit", TrackerType.BOAT, false);
        Tracker anders = trackers.save(Tracker.builder().naam("x").externeId("routes-x")
            .type(anderType()).actief(true).build());
        positie(a, 53, 1);
        positie(a, 52, 5);
        positie(a, 10, 40);
        positie(b, 51, 2);
        positie(uit, 50, 1);
        positie(anders, 49, 1);

        mvc.perform(get("/api/kaart/routes/BOAT").param("uur", "23"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$['" + a.getId() + "'].length()").value(2))
            .andExpect(jsonPath("$['" + a.getId() + "'][0][0]").value(52.0))
            .andExpect(jsonPath("$['" + a.getId() + "'][1][0]").value(53.0))
            .andExpect(jsonPath("$['" + b.getId() + "'].length()").value(1))
            .andExpect(jsonPath("$['" + uit.getId() + "']").doesNotExist())
            .andExpect(jsonPath("$['" + anders.getId() + "']").doesNotExist());
    }

    private static TrackerType anderType() {
        for (TrackerType t : TrackerType.values()) if (t != TrackerType.BOAT) return t;
        throw new IllegalStateException();
    }

    @Test
    void weigertEenTeLangePeriode() throws Exception {
        mvc.perform(get("/api/kaart/routes/BOAT").param("uur", "168")).andExpect(status().isOk());
        mvc.perform(get("/api/kaart/routes/BOAT").param("uur", "169")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/kaart/routes/BOAT").param("uur", "0")).andExpect(status().isBadRequest());
    }
}
