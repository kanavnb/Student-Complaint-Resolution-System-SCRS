package kg.alatoo.scrs;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end API scenarios against an in-memory database, seeded with the demo accounts. */
@SpringBootTest
@AutoConfigureMockMvc
class ComplaintFlowIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    // ---------- auth ----------

    @Test
    void registerAlwaysCreatesStudentEvenIfAdminRequested() throws Exception {
        String email = unique("hacker");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"password123","firstName":"A","lastName":"B","role":"ADMIN"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.user.password").doesNotExist());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String email = unique("dup");
        register(email);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registerBody(email)))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"not-an-email","password":"short","firstName":"","lastName":"B"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.firstName").exists());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@alatoo.edu.kg\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiRequiresToken() throws Exception {
        mvc.perform(get("/api/complaints")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/complaints").header("Authorization", "Bearer garbage"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- workflow ----------

    @Test
    void fullLifecycleFromSubmissionToClose() throws Exception {
        String student = register(unique("stud"));
        String staff = login("staff@alatoo.edu.kg");
        long staffId = me(staff).get("id").asLong();

        // submit: routed automatically by type
        JsonNode created = body(mvc.perform(post("/api/complaints").header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Wi-Fi down in block B\",\"description\":\"No connection since Monday\",\"type\":\"IT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.department.name").value("IT Support")));
        long id = created.get("id").asLong();

        // skipping steps is refused
        mvc.perform(post("/api/complaints/{id}/start", id).header("Authorization", bearer(staff)))
                .andExpect(status().isForbidden()); // not assigned yet

        act(staff, "/api/complaints/" + id + "/assign", "{\"staffId\":" + staffId + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ASSIGNED"));
        act(staff, "/api/complaints/" + id + "/start", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        act(staff, "/api/complaints/" + id + "/resolve", "{\"resolution\":\"Router replaced\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLUTION_ANNOUNCED"));

        // student rejects once, staff resolves again, student accepts
        act(student, "/api/complaints/" + id + "/confirm", "{\"accepted\":false,\"comment\":\"Still slow\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        act(staff, "/api/complaints/" + id + "/resolve", "{\"resolution\":\"Second access point added\"}")
                .andExpect(status().isOk());
        act(student, "/api/complaints/" + id + "/confirm", "{\"accepted\":true}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED_BY_STUDENT"));
        act(staff, "/api/complaints/" + id + "/close", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.history.length()").value(8));

        // closed is final
        act(student, "/api/complaints/" + id + "/confirm", "{\"accepted\":false}")
                .andExpect(status().isConflict());
    }

    @Test
    void studentsCannotSeeOrManageOthersComplaints() throws Exception {
        String alice = register(unique("alice"));
        String bob = register(unique("bob"));
        long id = createComplaint(alice, "Broken chair");

        mvc.perform(get("/api/complaints/{id}", id).header("Authorization", bearer(bob)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/complaints/{id}", id).header("Authorization", bearer(bob)))
                .andExpect(status().isForbidden());
        act(bob, "/api/complaints/" + id + "/assign", "{\"staffId\":1}")
                .andExpect(status().isForbidden());

        JsonNode bobsList = body(mvc.perform(get("/api/complaints").header("Authorization", bearer(bob)))
                .andExpect(status().isOk()));
        assertThat(bobsList.get("content")).isEmpty();
    }

    @Test
    void staffCannotSubmitAndAdminEndpointsNeedAdmin() throws Exception {
        String staff = login("staff@alatoo.edu.kg");
        act(staff, "/api/complaints", "{\"title\":\"t\",\"description\":\"d\",\"type\":\"IT\"}")
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").header("Authorization", bearer(staff)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").header("Authorization", bearer(login("admin@alatoo.edu.kg"))))
                .andExpect(status().isOk());
    }

    @Test
    void authorCanDeleteOnlyWhileNew() throws Exception {
        String student = register(unique("del"));
        String admin = login("admin@alatoo.edu.kg");
        long adminId = me(admin).get("id").asLong();

        long draft = createComplaint(student, "Typo complaint");
        mvc.perform(delete("/api/complaints/{id}", draft).header("Authorization", bearer(student)))
                .andExpect(status().isNoContent());

        long assigned = createComplaint(student, "Real complaint");
        act(admin, "/api/complaints/" + assigned + "/assign", "{\"staffId\":" + adminId + "}").andExpect(status().isOk());
        mvc.perform(delete("/api/complaints/{id}", assigned).header("Authorization", bearer(student)))
                .andExpect(status().isForbidden());
    }

    // ---------- votes ----------

    @Test
    void studentsRateResolvedComplaintsOnce() throws Exception {
        String author = register(unique("author"));
        String voter = register(unique("voter"));
        String admin = login("admin@alatoo.edu.kg");
        long adminId = me(admin).get("id").asLong();
        long id = createComplaint(author, "Cold classroom");

        act(voter, "/api/complaints/" + id + "/vote", "{\"rating\":5}", "PUT")
                .andExpect(status().isConflict()); // not resolved yet

        act(admin, "/api/complaints/" + id + "/assign", "{\"staffId\":" + adminId + "}");
        act(admin, "/api/complaints/" + id + "/start", null);
        act(admin, "/api/complaints/" + id + "/resolve", "{\"resolution\":\"Heating fixed\"}");

        act(voter, "/api/complaints/" + id + "/vote", "{\"rating\":2}", "PUT").andExpect(status().isOk());
        act(voter, "/api/complaints/" + id + "/vote", "{\"rating\":4}", "PUT")
                .andExpect(jsonPath("$.voteCount").value(1))
                .andExpect(jsonPath("$.myRating").value(4));
        act(author, "/api/complaints/" + id + "/vote", "{\"rating\":5}", "PUT")
                .andExpect(jsonPath("$.voteCount").value(2))
                .andExpect(jsonPath("$.averageRating").value(4.5));
        act(voter, "/api/complaints/" + id + "/vote", "{\"rating\":9}", "PUT")
                .andExpect(status().isBadRequest());

        // other students see the resolved complaint without the author's name
        mvc.perform(get("/api/complaints/{id}", id).header("Authorization", bearer(voter)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdBy").doesNotExist());

        // and it is listed publicly, still without the author
        JsonNode pub = body(mvc.perform(get("/api/complaints/public?size=100").header("Authorization", bearer(voter)))
                .andExpect(status().isOk()));
        assertThat(pub.get("content").findValues("id").stream().map(JsonNode::asLong)).contains(id);
        assertThat(pub.get("content").findValues("createdBy").stream().allMatch(JsonNode::isNull)).isTrue();
    }

    // ---------- files ----------

    @Test
    void attachmentsAreTypeCheckedAndPrivate() throws Exception {
        String author = register(unique("files"));
        String other = register(unique("other"));
        long id = createComplaint(author, "Leaking roof");

        var pdf = new MockMultipartFile("file", "photo.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
        JsonNode uploaded = body(mvc.perform(multipart("/api/complaints/{id}/files", id).file(pdf)
                        .header("Authorization", bearer(author)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("photo.pdf")));

        var exe = new MockMultipartFile("file", "virus.exe", "application/x-msdownload", new byte[]{1, 2});
        mvc.perform(multipart("/api/complaints/{id}/files", id).file(exe).header("Authorization", bearer(author)))
                .andExpect(status().isBadRequest());

        String fileUrl = "/api/complaints/" + id + "/files/" + uploaded.get("id").asLong();
        mvc.perform(get(fileUrl).header("Authorization", bearer(author)))
                .andExpect(status().isOk());
        mvc.perform(get(fileUrl).header("Authorization", bearer(other)))
                .andExpect(status().isForbidden());
    }

    // ---------- helpers ----------

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.kg";
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String registerBody(String email) {
        return "{\"email\":\"%s\",\"password\":\"password123\",\"firstName\":\"Test\",\"lastName\":\"User\"}".formatted(email);
    }

    private String register(String email) throws Exception {
        return body(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody(email))).andExpect(status().isCreated())).get("token").asText();
    }

    private String login(String email) throws Exception {
        return body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
                .andExpect(status().isOk())).get("token").asText();
    }

    private JsonNode me(String token) throws Exception {
        return body(mvc.perform(get("/api/users/me").header("Authorization", bearer(token))));
    }

    private long createComplaint(String token, String title) throws Exception {
        return body(act(token, "/api/complaints",
                "{\"title\":\"%s\",\"description\":\"details\",\"type\":\"FACILITY\"}".formatted(title))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private ResultActions act(String token, String url, String content) throws Exception {
        return act(token, url, content, "POST");
    }

    private ResultActions act(String token, String url, String content, String method) throws Exception {
        var req = request(org.springframework.http.HttpMethod.valueOf(method), url).header("Authorization", bearer(token));
        if (content != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(content);
        }
        return mvc.perform(req);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
