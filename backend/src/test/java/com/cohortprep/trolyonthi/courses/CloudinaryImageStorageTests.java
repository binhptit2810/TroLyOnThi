package com.cohortprep.trolyonthi.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.cohortprep.trolyonthi.common.ImageStorageException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.mockito.ArgumentCaptor;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cloudinarytest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.cloudinary.migrate-existing=true"
})
@ActiveProfiles("test")
class CloudinaryImageStorageTests {
    @MockitoBean CloudinaryImageClient cloudinary;
    @Autowired LectureImageService service;
    @Autowired LectureImageJobs jobs;
    @Autowired LectureImageRepository images;
    @Autowired JdbcTemplate db;

    @Test
    @SuppressWarnings("unchecked")
    void signsPrivateUploadReadAndDeleteAndRejectsPublicUploads() throws Exception {
        String id = "lectures/00000000-0000-0000-0000-000000000001";
        var http = mock(HttpClient.class);
        HttpResponse<byte[]> response = mock(HttpResponse.class);
        when(http.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(response);
        when(response.statusCode()).thenReturn(200);
        String asset = "{\"public_id\":\"" + id + "\",\"bytes\":3,\"type\":\"authenticated\"}";
        byte[] original = {1, 2, 3};
        when(response.body()).thenReturn(asset.getBytes(StandardCharsets.UTF_8), original,
                "{\"result\":\"not found\"}".getBytes(StandardCharsets.UTF_8),
                asset.replace("authenticated", "upload").getBytes(StandardCharsets.UTF_8));
        var client = new CloudinaryImageClient(true, "demo", "test", "dummy", new ObjectMapper(), http);
        client.put(id, original, "image/png");
        assertThat(client.get(id)).isEqualTo(original);
        client.delete(id);
        assertThatThrownBy(() -> client.put(id, original, "image/png")).isInstanceOf(ImageStorageException.class);
        var requests = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http, times(4)).send(requests.capture(), any());
        var sent = requests.getAllValues();
        assertThat(sent.get(0).uri().toString()).isEqualTo("https://api.cloudinary.com/v1_1/demo/image/upload");
        assertThat(sent.get(0).headers().firstValue("Content-Type").orElseThrow()).startsWith("multipart/form-data;");
        assertThat(sent.get(1).uri().toString())
                .isEqualTo("https://res.cloudinary.com/demo/image/authenticated/s--rdkB-ZVn--/" + id);
        assertThat(sent.get(2).uri().toString()).endsWith("/image/destroy");
        when(response.statusCode()).thenReturn(401);
        assertThatThrownBy(() -> client.get(id)).isInstanceOf(ImageStorageException.class);
    }

    @Test
    void privateUploadsVerifiedMigrationAndCascadeCleanup() {
        db.update("insert into users (id,email,display_name,role,status) values (901,'cloudinary@example.com','Cloudinary','STUDENT','ACTIVE')");
        db.update("insert into courses (id,owner_id,name) values (902,901,'Test')");
        db.update("insert into course_sessions (id,course_id,name) values (904,902,'Session')");
        db.update("insert into chapters (id,course_id,session_id,name,position) values (903,902,904,'Test',1)");
        byte[] png = {(byte) 137,80,78,71,13,10,26,10,0,0,0,13,73,72,68,82};
        var file = new MockMultipartFile("file", "a.png", "image/png", png);
        var local = service.uploadImage(901L,902L,903L,file);
        assertThat(images.findById(local.id()).orElseThrow().getImageData()).isEqualTo(png);
        Map<String, byte[]> objects = new HashMap<>();
        when(cloudinary.enabled()).thenReturn(true);
        when(cloudinary.location()).thenReturn("cloudinary/test");
        doAnswer(call -> objects.put(call.getArgument(0), call.getArgument(1)))
                .when(cloudinary).put(anyString(),any(),anyString());
        when(cloudinary.get(anyString())).thenAnswer(call -> objects.get(call.<String>getArgument(0)));
        var remote = service.uploadImage(901L,902L,903L,file);
        assertThat(images.findById(remote.id()).orElseThrow().getImageData()).isNull();
        assertThat(service.getOwnedImage(901L,902L,903L,remote.id()).bytes()).isEqualTo(png);
        assertThat(service.getOwnedImage(901L,902L,903L,local.id()).bytes()).isEqualTo(png);
        clearInvocations(cloudinary);
        assertThatThrownBy(() -> service.getOwnedImage(999L,902L,903L,remote.id()))
                .isInstanceOf(com.cohortprep.trolyonthi.common.ForbiddenException.class);
        verify(cloudinary, never()).get(anyString());
        doReturn(new byte[]{0}).when(cloudinary).get(anyString());
        jobs.migrateBatch();
        assertThat(images.findById(local.id()).orElseThrow().getImageData()).isEqualTo(png);
        assertThatThrownBy(() -> service.uploadImage(901L,902L,903L,file))
                .isInstanceOf(ImageStorageException.class);
        assertThat(images.count()).isEqualTo(2);
        doAnswer(call -> objects.get(call.<String>getArgument(0))).when(cloudinary).get(anyString());
        jobs.migrateBatch();
        assertThat(images.findById(local.id()).orElseThrow().getImageData()).isNull();
        assertThat(service.getOwnedImage(901L,902L,903L,local.id()).bytes()).isEqualTo(png);
        db.update("update lecture_image_objects set created_at = ?", Instant.now().minusSeconds(172800));
        jobs.removeUnlinkedObjects();
        verify(cloudinary, times(2)).delete(anyString());
        db.update("update lecture_image_objects set deletion_requested=true,created_at=CURRENT_TIMESTAMP");
        jobs.removeUnlinkedObjects();
        verify(cloudinary, times(2)).delete(anyString());
        db.update("delete from chapters where id=903");
        doThrow(new ImageStorageException()).doNothing().when(cloudinary).delete(anyString());
        jobs.removeUnlinkedObjects();
        assertThat(db.queryForObject("select count(*) from lecture_image_objects", Integer.class)).isEqualTo(2);
        jobs.removeUnlinkedObjects();
        assertThat(db.queryForObject("select count(*) from lecture_image_objects", Integer.class)).isZero();
    }
}
