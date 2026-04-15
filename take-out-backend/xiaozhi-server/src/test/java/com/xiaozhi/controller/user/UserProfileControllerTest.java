package com.xiaozhi.controller.user;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.entity.User;
import com.xiaozhi.exception.BaseException;
import com.xiaozhi.mapper.UserMapper;
import com.xiaozhi.service.ImageUploadService;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;

class UserProfileControllerTest {

    UserMapper users = mock(UserMapper.class);
    ImageUploadService images = mock(ImageUploadService.class);
    UserProfileController controller = new UserProfileController(users, images);

    @BeforeEach
    void setup() {
        BaseContext.setCurrentId(42L);
        when(users.getById(42L)).thenReturn(
            User.builder()
                .id(42L)
                .name("旧昵称")
                .avatar("old.png")
                .openid("private-openid")
                .phone("private-phone")
                .build()
        );
    }

    @AfterEach
    void clean() {
        BaseContext.removeCurrentId();
    }

    @Test
    void exposesOnlyPublicProfile() {
        java.util.Map<String, Object> profile = controller.get().getData();
        assertEquals(3, profile.size());
        assertFalse(profile.containsKey("openid"));
        assertFalse(profile.containsKey("phone"));
        assertEquals(42L, profile.get("id"));
    }

    @Test
    void nicknameUpdateKeepsAvatarAndTargetsAuthenticatedUser() throws Exception {
        when(users.updateProfile(42L, "新昵称", "old.png")).thenReturn(1);
        assertEquals(
            "新昵称",
            controller.save(" 新昵称 ", null, new MockHttpServletRequest()).getData().get("name")
        );
        verify(users).updateProfile(42L, "新昵称", "old.png");
        verifyNoInteractions(images);
    }

    @Test
    void invalidNamesNeverWrite() {
        assertThrows(BaseException.class, () ->
            controller.save(" ", null, new MockHttpServletRequest())
        );
        assertThrows(BaseException.class, () ->
            controller.save("x".repeat(33), null, new MockHttpServletRequest())
        );
        assertThrows(BaseException.class, () ->
            controller.save("a\nb", null, new MockHttpServletRequest())
        );
        verify(users, never()).updateProfile(any(), any(), any());
    }

    @Test
    void missingLoginCannotReadProfile() {
        BaseContext.removeCurrentId();
        assertThrows(BaseException.class, () -> controller.get());
    }
}
