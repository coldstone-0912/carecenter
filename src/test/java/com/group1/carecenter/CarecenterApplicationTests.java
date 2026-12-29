package com.group1.carecenter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CarecenterApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    private String login(String user, String password) throws Exception {
        String result = mvc.perform(post("/api/login").contentType("application/json")
            .content(json.writeValueAsString(java.util.Map.of("username",user,"password",password))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(result).get("token").asText();
    }
    private long create(String path, String auth, String body) throws Exception {
        String result = mvc.perform(post(path).header("Authorization",auth).contentType("application/json").content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(result).get("id").asLong();
    }
    @Test void workflowAndAuthorization() throws Exception {
        mvc.perform(get("/api/summary")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/login").contentType("application/json").content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());
        String admin = login("admin","test-admin-password");
        String nurse = login("nurse","test-nurse-password");
        mvc.perform(post("/api/residents").header("Authorization",nurse).contentType("application/json")
            .content("{\"name\":\"Test\",\"careLevel\":2}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/residents").header("Authorization",admin).contentType("application/json")
            .content("{\"name\":\"Test\",\"careLevel\":9}")).andExpect(status().isBadRequest());
        long resident = create("/api/residents",admin,"{\"name\":\"Test\",\"careLevel\":2}");
        long second = create("/api/residents",admin,"{\"name\":\"Second\",\"careLevel\":1}");
        long bed = create("/api/beds",admin,"{\"label\":\"TEST-101\"}");
        mvc.perform(put("/api/residents/" + resident).header("Authorization",admin).contentType("application/json")
            .content("{\"name\":\"Updated\",\"careLevel\":3}")).andExpect(status().isNoContent());
        mvc.perform(put("/api/beds/" + bed).header("Authorization",nurse).contentType("application/json")
            .content("{\"label\":\"TEST-102\"}")).andExpect(status().isForbidden());
        mvc.perform(put("/api/beds/" + bed).header("Authorization",admin).contentType("application/json")
            .content("{\"label\":\"TEST-102\"}")).andExpect(status().isNoContent());
        String admission = "{\"residentId\":" + resident + ",\"bedId\":" + bed + "}";
        long stay = create("/api/stays",admin,admission);
        mvc.perform(post("/api/stays").header("Authorization",admin).contentType("application/json")
            .content("{\"residentId\":" + second + ",\"bedId\":" + bed + "}")).andExpect(status().isConflict());
        create("/api/records",nurse,"{\"residentId\":" + resident + ",\"note\":\"Routine check\"}");
        mvc.perform(post("/api/stays/" + stay + "/discharge").header("Authorization",admin)).andExpect(status().isNoContent());
        mvc.perform(post("/api/stays/" + stay + "/discharge").header("Authorization",admin)).andExpect(status().isConflict());
        mvc.perform(post("/api/records").header("Authorization",nurse).contentType("application/json")
            .content("{\"residentId\":" + resident + ",\"note\":\"Late\"}")).andExpect(status().isConflict());
        mvc.perform(post("/api/logout").header("Authorization",nurse)).andExpect(status().isNoContent());
        mvc.perform(get("/api/me").header("Authorization",nurse)).andExpect(status().isUnauthorized());
    }
}
