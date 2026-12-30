/*
 * Minimal H4 relay for Android Mi Band emulator Bluetooth passthrough.
 *
 * Runs as root (started through su), opens the phone's HCI transport
 * (usually /dev/scsc_h4_0), listens on a Unix-domain socket and forwards raw
 * H4 bytes to/from the emulator's QEMU chardev for one connection.  Using a
 * Unix socket keeps the app from needing network permissions or opening a
 * TCP port.  Standard output is a tiny line protocol for the app:
 *
 *   READY <pid>      listening, socket path is ready for QEMU to connect to
 *   CONNECTED        QEMU connected (optional informational line)
 *   ERROR <message>  startup failure; process exits non-zero
 *
 * Packets from QEMU are framed into single HCI packets before each write()
 * to the kernel driver, which expects one complete H4 packet per write.
 */
#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <signal.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/un.h>
#include <time.h>
#include <unistd.h>

#define ACCEPT_TIMEOUT_MS 60000
#define TXBUF_SIZE 8192

static void say(const char *fmt, ...)
{
    va_list ap;
    va_start(ap, fmt);
    vfprintf(stdout, fmt, ap);
    va_end(ap);
    fputc('\n', stdout);
    fflush(stdout);
}

static int write_all(int fd, const unsigned char *buf, int len)
{
    int off = 0;
    while (off < len) {
        int n = write(fd, buf + off, len - off);
        if (n > 0) {
            off += n;
        } else if (n < 0 && errno == EINTR) {
            continue;
        } else if (n < 0 && (errno == EAGAIN || errno == EWOULDBLOCK)) {
            struct timespec ts = { 0, 500000 };
            nanosleep(&ts, NULL);
        } else {
            return -1;
        }
    }
    return 0;
}

static int h4_packet_len(const unsigned char *buf, int avail)
{
    if (avail < 1) {
        return 0;
    }
    switch (buf[0]) {
    case 0x01: /* HCI command */
    case 0x03: /* SCO data */
        if (avail < 4) {
            return 0;
        }
        return 4 + buf[3];
    case 0x02: /* ACL data */
    case 0x05: /* ISO data */
        if (avail < 5) {
            return 0;
        }
        return 5 + (buf[3] | (buf[4] << 8));
    case 0x04: /* HCI event */
        if (avail < 3) {
            return 0;
        }
        return 3 + buf[2];
    default:
        return -1;
    }
}

int main(int argc, char **argv)
{
    const char *dev = argc > 1 ? argv[1] : "/dev/scsc_h4_0";
    const char *sock_path = argc > 2 ? argv[2] : NULL;
    int fd, srv, cli = -1;
    struct sockaddr_un addr;
    unsigned char buf[4096];
    unsigned char txbuf[TXBUF_SIZE];
    int txlen = 0;

    if (sock_path == NULL || sock_path[0] == '\0' ||
        strlen(sock_path) >= sizeof(addr.sun_path)) {
        say("ERROR invalid socket path");
        return 2;
    }

    signal(SIGPIPE, SIG_IGN);

    fd = open(dev, O_RDWR | O_NOCTTY | O_NONBLOCK);
    if (fd < 0) {
        say("ERROR cannot open %s: %s", dev, strerror(errno));
        return 2;
    }

    srv = socket(AF_UNIX, SOCK_STREAM, 0);
    if (srv < 0) {
        say("ERROR socket: %s", strerror(errno));
        close(fd);
        return 2;
    }
    memset(&addr, 0, sizeof(addr));
    addr.sun_family = AF_UNIX;
    strncpy(addr.sun_path, sock_path, sizeof(addr.sun_path) - 1);
    unlink(sock_path);
    if (bind(srv, (struct sockaddr *)&addr, sizeof(addr)) < 0) {
        say("ERROR bind: %s", strerror(errno));
        close(srv);
        close(fd);
        return 2;
    }
    chmod(sock_path, 0666);
    if (listen(srv, 1) < 0) {
        say("ERROR listen: %s", strerror(errno));
        close(srv);
        close(fd);
        unlink(sock_path);
        return 2;
    }
    say("READY %d", (int)getpid());

    {
        struct pollfd pfd = { .fd = srv, .events = POLLIN };
        int r;
        do {
            r = poll(&pfd, 1, ACCEPT_TIMEOUT_MS);
        } while (r < 0 && errno == EINTR);
        if (r <= 0) {
            say("ERROR accept timeout");
            close(srv);
            close(fd);
            unlink(sock_path);
            return 3;
        }
    }
    cli = accept(srv, NULL, NULL);
    close(srv);
    if (cli < 0) {
        say("ERROR accept: %s", strerror(errno));
        close(fd);
        unlink(sock_path);
        return 2;
    }
    say("CONNECTED");

    for (;;) {
        struct pollfd pf[2] = {
            { .fd = fd, .events = POLLIN },
            { .fd = cli, .events = POLLIN },
        };
        int r = poll(pf, 2, -1);
        if (r < 0) {
            if (errno == EINTR) {
                continue;
            }
            say("ERROR poll: %s", strerror(errno));
            break;
        }
        if (pf[0].revents & (POLLERR | POLLHUP | POLLNVAL)) {
            break;
        }
        if (pf[1].revents & (POLLERR | POLLHUP | POLLNVAL)) {
            break;
        }
        if (pf[0].revents & POLLIN) {
            int n = read(fd, buf, sizeof(buf));
            if (n > 0) {
                if (write_all(cli, buf, n) < 0) {
                    break;
                }
            } else if (n == 0) {
                break;
            } else if (errno != EAGAIN && errno != EWOULDBLOCK && errno != EINTR) {
                say("ERROR read %s: %s", dev, strerror(errno));
                break;
            }
        }
        if (pf[1].revents & POLLIN) {
            int n = recv(cli, buf, sizeof(buf), 0);
            if (n < 0 && (errno == EAGAIN || errno == EWOULDBLOCK ||
                          errno == EINTR)) {
                continue;
            }
            if (n <= 0) {
                break;
            }
            if (n > TXBUF_SIZE - txlen) {
                say("ERROR tx buffer overflow");
                break;
            }
            memcpy(txbuf + txlen, buf, n);
            txlen += n;
            for (;;) {
                int need = h4_packet_len(txbuf, txlen);
                if (need <= 0) {
                    if (need < 0) {
                        say("ERROR bad H4 type 0x%02x", txbuf[0]);
                        txlen = 0;
                    }
                    break;
                }
                if (txlen < need) {
                    break;
                }
                if (write_all(fd, txbuf, need) < 0) {
                    say("ERROR write %s: %s", dev, strerror(errno));
                    txlen = 0;
                    goto done;
                }
                memmove(txbuf, txbuf + need, txlen - need);
                txlen -= need;
            }
        }
    }

done:
    /* Leave the physical controller idle once the emulated band is gone. */
    {
        static const unsigned char reset_cmd[4] = { 0x01, 0x03, 0x0c, 0x00 };
        if (write_all(fd, reset_cmd, sizeof(reset_cmd)) == 0) {
            struct timespec ts = { 0, 30000000 };
            nanosleep(&ts, NULL);
        }
    }
    close(cli);
    close(fd);
    unlink(sock_path);
    return 0;
}
