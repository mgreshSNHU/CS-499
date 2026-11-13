package com.example.impetus;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AuthenticationFlowTest {

    @Rule
    public final InstantTaskExecutorRule instantTaskExecutorRule =
            new InstantTaskExecutorRule();

    private final FakeUserRepository repository =
            new FakeUserRepository();

    private final AuthenticationService service =
            new AuthenticationService(repository);

    private final QueuedExecutor executor = new QueuedExecutor();

    @Test
    public void missingCredentialsNeverReachRepository() {
        assertEquals(
                AuthenticationService.Status.USERNAME_REQUIRED,
                service.authenticate("   ", "password", false).status
        );

        assertEquals(
                AuthenticationService.Status.PASSWORD_REQUIRED,
                service.authenticate("Michael", "", false).status
        );

        assertEquals(
                AuthenticationService.Status.PASSWORD_REQUIRED,
                service.authenticate("Michael", null, false).status
        );

        assertEquals(0, repository.loginCalls);
        assertEquals(0, repository.createCalls);
    }

    @Test
    public void minimumLengthAppliesOnlyToRegistration() {
        assertEquals(
                AuthenticationService.Status.PASSWORD_TOO_SHORT,
                service.authenticate("Michael", "12345", true).status
        );

        assertEquals(0, repository.createCalls);

        assertEquals(
                AuthenticationService.Status.SUCCESS,
                service.authenticate("Michael", "12345", false).status
        );

        assertEquals(1, repository.loginCalls);
    }

    @Test
    public void trimsUsernameButPreservesPasswordExactly() {
        String password = " Café-123! ";

        AuthenticationService.Result result =
                service.authenticate(
                        "  Michael  ",
                        password,
                        true
                );

        assertEquals(AuthenticationService.Status.SUCCESS, result.status);
        assertEquals(9L, result.userId);
        assertEquals("Michael", repository.lastUsername);
        assertEquals(password, repository.lastPassword);
    }

    @Test
    public void distinguishesDuplicateUsernameFromInvalidCredentials() {
        repository.createResult = -1;
        repository.loginResult = -1;

        assertEquals(
                AuthenticationService.Status.USERNAME_EXISTS,
                service.authenticate(
                        "Michael", "password", true
                ).status
        );

        assertEquals(
                AuthenticationService.Status.INVALID_CREDENTIALS,
                service.authenticate(
                        "Michael", "password", false
                ).status
        );
    }

    @Test
    public void pendingAndCompletedRegistrationCannotBeSubmittedTwice() {
        LoginViewModel viewModel = createViewModel();

        viewModel.submit("Michael", "password", true);
        viewModel.submit("Michael", "password", true);

        assertEquals(
                LoginViewModel.Phase.WORKING,
                viewModel.getState().getValue().phase
        );
        assertEquals(1, executor.tasks.size());

        executor.runNext();

        LoginViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(LoginViewModel.Phase.FINISHED, state.phase);
        assertEquals(
                AuthenticationService.Status.SUCCESS,
                state.result.status
        );
        assertTrue(state.creatingAccount);
        assertEquals(1, repository.createCalls);

        viewModel.submit("Michael", "password", true);

        assertEquals(0, executor.tasks.size());
        assertEquals(1, repository.createCalls);
    }

    @Test
    public void storageFailureIsReportedAndAllowsRetry() {
        LoginViewModel viewModel = createViewModel();
        repository.throwOnOperation = true;

        viewModel.submit("Michael", "password", false);
        executor.runNext();

        assertEquals(
                LoginViewModel.Phase.FAILED,
                viewModel.getState().getValue().phase
        );

        viewModel.clearError();

        assertEquals(
                LoginViewModel.Phase.IDLE,
                viewModel.getState().getValue().phase
        );

        repository.throwOnOperation = false;

        viewModel.submit("Michael", "password", false);
        executor.runNext();

        assertEquals(
                AuthenticationService.Status.SUCCESS,
                viewModel.getState().getValue().result.status
        );
        assertEquals(2, repository.loginCalls);
    }

    @Test
    public void rejectedCredentialsCanBeAcknowledgedAndRetried() {
        LoginViewModel viewModel = createViewModel();
        repository.loginResult = -1;

        viewModel.submit("Michael", "wrong-password", false);
        executor.runNext();

        assertEquals(
                AuthenticationService.Status.INVALID_CREDENTIALS,
                viewModel.getState().getValue().result.status
        );

        viewModel.clearError();

        assertEquals(
                LoginViewModel.Phase.IDLE,
                viewModel.getState().getValue().phase
        );

        repository.loginResult = 9L;

        viewModel.submit("Michael", "correct-password", false);
        executor.runNext();

        assertEquals(
                AuthenticationService.Status.SUCCESS,
                viewModel.getState().getValue().result.status
        );

        // Clearing errors must not discard a successful result.
        viewModel.clearError();

        assertEquals(
                AuthenticationService.Status.SUCCESS,
                viewModel.getState().getValue().result.status
        );
    }

    private LoginViewModel createViewModel() {
        return new LoginViewModel(service, executor);
    }

    private static class QueuedExecutor implements Executor {

        final Queue<Runnable> tasks = new ArrayDeque<>();

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        void runNext() {
            tasks.remove().run();
        }
    }

    private static class FakeUserRepository implements UserRepository {

        long createResult = 9L;
        long loginResult = 9L;

        int createCalls;
        int loginCalls;

        boolean throwOnOperation;

        String lastUsername;
        String lastPassword;

        @Override
        public long createUser(String username, String password) {
            createCalls++;
            recordOperation(username, password);
            return createResult;
        }

        @Override
        public long authenticateUser(String username, String password) {
            loginCalls++;
            recordOperation(username, password);
            return loginResult;
        }

        @Override
        public String getUsername(long userId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public double getGoalWeight(long userId) {
            throw new UnsupportedOperationException();
        }

        private void recordOperation(
                String username,
                String password
        ) {
            if (throwOnOperation) {
                throw new IllegalStateException(
                        "Simulated storage failure"
                );
            }

            lastUsername = username;
            lastPassword = password;
        }
    }
}