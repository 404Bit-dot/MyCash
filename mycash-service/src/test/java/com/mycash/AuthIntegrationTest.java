package com.mycash;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import com.mycash.error.ErrorBody;
import com.mycash.modules.user.dto.LoginRequest;
import com.mycash.modules.user.dto.RegisterRequest;
import com.mycash.modules.user.dto.TokenResponse;
import com.mycash.modules.user.dto.UserResponse;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private String base() {
        return "http://localhost:" + port;
    }

    @Test
    void registerLoginAndFetchProfile() {
        String u = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        ResponseEntity<TokenResponse> reg = restTemplate.postForEntity(
                base() + "/api/v1/auth/register",
                new RegisterRequest(u, "password12", "nick"),
                TokenResponse.class);
        assertThat(reg.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(reg.getBody()).isNotNull();
        assertThat(reg.getBody().accessToken()).isNotBlank();

        ResponseEntity<UserResponse> me = restTemplate.exchange(
                base() + "/api/v1/users/me",
                HttpMethod.GET,
                new HttpEntity<>(bearer(reg.getBody().accessToken())),
                UserResponse.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody()).isNotNull();
        assertThat(me.getBody().username()).isEqualTo(u);
        assertThat(me.getBody().nickname()).isEqualTo("nick");
    }

    @Test
    void duplicateRegisterReturns409() {
        String u = "dup" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        restTemplate.postForEntity(
                base() + "/api/v1/auth/register",
                new RegisterRequest(u, "password12", null),
                TokenResponse.class);

        ResponseEntity<ErrorBody> second = restTemplate.postForEntity(
                base() + "/api/v1/auth/register",
                new RegisterRequest(u, "password12", null),
                ErrorBody.class);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(second.getBody()).isNotNull();
        assertThat(second.getBody().code()).isEqualTo("USERNAME_EXISTS");
    }

    @Test
    void loginWithWrongPasswordReturns401() {
        String u = "login" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        restTemplate.postForEntity(
                base() + "/api/v1/auth/register",
                new RegisterRequest(u, "password12", null),
                TokenResponse.class);

        ResponseEntity<ErrorBody> bad = restTemplate.postForEntity(
                base() + "/api/v1/auth/login", new LoginRequest(u, "wrongpass"), ErrorBody.class);
        assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(bad.getBody()).isNotNull();
        assertThat(bad.getBody().code()).isEqualTo("INVALID_CREDENTIALS");
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }
}
