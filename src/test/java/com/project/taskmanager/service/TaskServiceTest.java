package com.project.taskmanager.service;

import com.project.taskmanager.dto.request.CreateTask;
import com.project.taskmanager.dto.response.TaskResponse;
import com.project.taskmanager.entity.Status;
import com.project.taskmanager.entity.Task;
import com.project.taskmanager.entity.User;
import com.project.taskmanager.exception.TaskNotFoundException;
import com.project.taskmanager.repository.TaskRepository;
import com.project.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TaskService, the class carrying the two behaviours that
 * matter most for correctness and security:
 *   1. a task can be marked complete, and
 *   2. a task lookup is scoped to the authenticated user, so one user
 *      can never read or modify another user's task.
 * SecurityContextHolder is a static holder, so it's mocked with
 * Mockito's mockStatic for the duration of each test.
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TaskService taskService;

    private User currentUser;
    private MockedStatic<SecurityContextHolder> securityContextHolderMock;

    private static final String CURRENT_USER_EMAIL = "alice@example.com";

    @BeforeEach
    void setUp() {
        currentUser = User.builder()
                .id(UUID.randomUUID())
                .name("Alice")
                .email(CURRENT_USER_EMAIL)
                .password("hashed")
                .build();

        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn(CURRENT_USER_EMAIL);

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);

        securityContextHolderMock = Mockito.mockStatic(SecurityContextHolder.class);
        securityContextHolderMock.when(SecurityContextHolder::getContext).thenReturn(securityContext);

        when(userRepository.findByEmailIgnoreCase(CURRENT_USER_EMAIL))
                .thenReturn(Optional.of(currentUser));
    }

    @AfterEach
    void tearDown() {
        securityContextHolderMock.close();
    }

    @Test
    void completeTask_setsStatusToCompleted_whenTaskBelongsToCurrentUser() {
        UUID taskId = UUID.randomUUID();
        Task existingTask = Task.builder()
                .id(taskId)
                .user(currentUser)
                .title("Write report")
                .status(Status.IN_PROGRESS)
                .dueDate(LocalDateTime.now().plusDays(1))
                .build();

        when(taskRepository.findByIdAndUser(taskId, currentUser))
                .thenReturn(Optional.of(existingTask));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponse response = taskService.completeTask(taskId);

        assertThat(response.status()).isEqualTo(Status.COMPLETED);

        ArgumentCaptor<Task> savedTaskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(savedTaskCaptor.capture());
        assertThat(savedTaskCaptor.getValue().getStatus()).isEqualTo(Status.COMPLETED);
    }

    @Test
    void completeTask_throwsTaskNotFound_whenTaskDoesNotBelongToCurrentUser() {
        UUID taskId = UUID.randomUUID();
        // findByIdAndUser is scoped to currentUser, so a task owned by
        // someone else (or a nonexistent id) simply won't be found.
        when(taskRepository.findByIdAndUser(taskId, currentUser)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.completeTask(taskId))
                .isInstanceOf(TaskNotFoundException.class);

        verify(taskRepository, never()).save(any());
    }

    @Test
    void createTask_defaultsStatusToPending_whenStatusNotProvided() {
        CreateTask request = new CreateTask(
                "New task", "Some description", LocalDateTime.now().plusDays(2), null);

        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            t.setCreatedAt(LocalDateTime.now());
            t.setUpdatedAt(LocalDateTime.now());
            return t;
        });

        TaskResponse response = taskService.createTask(request);

        assertThat(response.status()).isEqualTo(Status.PENDING);
        assertThat(response.title()).isEqualTo("New task");
    }
}
