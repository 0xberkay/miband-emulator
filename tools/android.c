#define _GNU_SOURCE
#include <signal.h>
#include <unistd.h>
#include <stdio.h>
#include <fcntl.h>
#ifdef __x86_64__
int access(const char *path, int mode) { return faccessat(AT_FDCWD, path, mode, 0); }
#endif
static void unsupported(int s, siginfo_t *info, void *u) {
    char text[96];
    int len = snprintf(text, sizeof text, "Android unsupported syscall: %d\n", info->si_syscall);
    write(2, text, len);
    _exit(159);
}
__attribute__((constructor(101))) static void diagnostics(void) {
    struct sigaction sa = { .sa_sigaction = unsupported, .sa_flags = SA_SIGINFO };
    sigaction(SIGSYS, &sa, NULL);
}
