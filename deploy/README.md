# Deploy the website to a VPS

The **Website** workflow builds and tests the site on pull requests and pushes to
`main`. Download the `shima-sanpo-website` ZIP from the run to get the whole site,
including dictionary packs. When production deployment is enabled, pushes to
`main` and manual runs on `main` also upload the build to the VPS. Python on the VPS
activates each release with a single symlink switch and retains two previous
releases.

## VPS

Use a Linux VPS with OpenSSH, Python 3.12 or newer, and Caddy. The GitHub runner
needs an SSH route to the VPS. Caddy needs ports 80 and 443 for public HTTPS.
If a web server already serves those ports, add this site to that server or
adapt its existing proxy configuration.

1. On a trusted machine, generate a dedicated SSH key for Actions.

   ```sh
   ssh-keygen -t ed25519 -N '' -C shima-sanpo-github-actions -f ./shima-deploy-key
   ```

2. On the VPS, create a dedicated user with no sudo access. Install the receiver
   from this repository as root, with the following commands run from a copy
   of the repo.

   ```sh
   sudo useradd --create-home --shell /bin/sh shima-deploy
   sudo install -d -m 0755 -o shima-deploy -g shima-deploy /srv/shima-sanpo
   sudo install -d -m 0755 /usr/local/libexec
   sudo install -m 0755 deploy/receive-release.py /usr/local/libexec/shima-deploy
   sudo install -d -m 0700 -o shima-deploy -g shima-deploy /home/shima-deploy/.ssh
   sudo -u shima-deploy touch /home/shima-deploy/.ssh/authorized_keys
   sudo chmod 0600 /home/shima-deploy/.ssh/authorized_keys
   sudoedit /home/shima-deploy/.ssh/authorized_keys
   ```

   Add the public key on a single line, keeping the options shown here.

   ```text
   restrict,command="/usr/local/libexec/shima-deploy" ssh-ed25519 PUBLIC_KEY shima-sanpo-github-actions
   ```

   Read the SSH server's public key from `/etc/ssh/ssh_host_ed25519_key.pub`
   through the VPS console or a verified connection. Use that key to assemble
   the pinned entry `ssh-host.example.com ssh-ed25519 PUBLIC_HOST_KEY` for
   `known_hosts`. For a nondefault SSH port, use
   `[ssh-host.example.com]:PORT ssh-ed25519 PUBLIC_HOST_KEY`.

3. Add the site block from [Caddyfile.example](Caddyfile.example) to the active
   Caddyfile with your real website hostname. Preserve other site blocks. Once
   DNS resolves to the VPS, validate and reload Caddy.

   ```sh
   sudo caddy validate --config /etc/caddy/Caddyfile
   sudo systemctl reload caddy
   ```

## Cloudflare DNS and HTTPS

In the active Cloudflare zone, add a DNS-only `A` record for the website hostname
and point it to the VPS IPv4 address. Add an `AAAA` record if the VPS also serves
this site over IPv6. Caddy obtains and renews the origin certificate once the
hostname resolves and the VPS can receive requests on the public HTTP and HTTPS
ports. Use a DNS-only hostname or an IP address for SSH.

If the site should use Cloudflare's proxy, enable it after Caddy has issued the
origin certificate and use **Full (strict)** TLS for that hostname. Preserve
settings used by the zone's other sites. Check that requests to
`/deployment.txt` honor the origin's `Cache-Control: no-cache` header if custom
cache rules apply.

[Cloudflare proxy status](https://developers.cloudflare.com/dns/proxy-status/) ·
[Cloudflare Full (strict)](https://developers.cloudflare.com/ssl/origin-configuration/ssl-modes/full-strict/) ·
[Caddy Automatic HTTPS](https://caddyserver.com/docs/automatic-https)

## GitHub Actions

In **Settings → Environments**, create `production-website` and limit it to
`main`. Add the following environment secrets.

| Secret | Value |
| --- | --- |
| `VPS_SSH_PRIVATE_KEY` | Contents of `shima-deploy-key` |
| `VPS_SSH_KNOWN_HOSTS` | Pinned SSH host key entry for the VPS |

In **Settings → Secrets and variables → Actions → Variables**, add these
repository variables.

| Variable | Value |
| --- | --- |
| `VPS_SSH_HOST` | VPS SSH hostname or IP |
| `VPS_SSH_USER` | `shima-deploy` |
| `VPS_SSH_PORT` | SSH port if different from 22 |
| `WEB_URL` | Public HTTPS URL, such as `https://study.example.com` |
| `VPS_DEPLOY_ENABLED` | `true` once the VPS and DNS are ready |

Run `make deploy` from the repository root with GitHub CLI authenticated
(`gh auth login`) as a user with write access to the repository. It runs the
Website workflow on GitHub's `main` branch and waits for it to finish. It then
waits up to ten minutes for [the live site](https://shima.elgansayer.com) to serve
that run's revision at `/deployment.txt` and checks that the home page and
dictionary manifest load over HTTPS. Use `make deploy WEB_URL=https://example.com`
to verify a different host.

On a private VPS, the workflow publishes the artifact and the timer described
below activates it. If the workflow succeeds but the live revision stays the
same, check the timer and service logs on the VPS.

## Pull releases from a private VPS

Use this option when the VPS can reach GitHub but the GitHub Actions runner
cannot reach the VPS. Leave `VPS_DEPLOY_ENABLED` unset so the workflow only builds
the website artifact.

Install GitHub CLI and use a credential with **Actions read** access for
`elgansayer/shima-sanpo`. The user service can use the deploy user's saved GitHub
CLI authentication or read `GH_TOKEN` from a mode-0600 file at
`~/.config/shima-sanpo/github.env`. The deploy account needs ownership of
`~/shima-sanpo`.

From this repository, install the script and units as the deploy user.

```sh
install -D -m 0755 deploy/pull-website.sh "$HOME/shima-sanpo/pull-website.sh"
install -D -m 0644 deploy/shima-website-pull.service "$HOME/.config/systemd/user/shima-website-pull.service"
install -D -m 0644 deploy/shima-website-pull.timer "$HOME/.config/systemd/user/shima-website-pull.timer"
systemctl --user daemon-reload
systemctl --user enable --now shima-website-pull.timer
```

For a timer that keeps running after logout, an administrator can enable
lingering for the deploy user with `loginctl enable-linger DEPLOY_USER`.
Use `systemctl --user start shima-website-pull.service` for an immediate check and
`journalctl --user -u shima-website-pull.service` to view its output.

Mount the whole `~/shima-sanpo` directory read-only at `/srv` in the nginx
container and set the nginx document root to `/srv/current`. The directory mount
lets nginx follow the relative symlink each time the script switches releases.
The script serves the Git revision at `/deployment.txt` and retains the previous
two releases.

The timer looks for a successful Website run from a push or manual dispatch on
the current `main` commit. It leaves the active release in place while that run
is unavailable or `main` changes during the download. Once a `main` release is
active, the script only advances to its descendants.

An administrator can seed an empty installation from an explicitly approved
successful pull-request run with
`~/shima-sanpo/pull-website.sh --bootstrap RUN_ID PR_HEAD_SHA`. Use the full
pull-request head SHA from the run. The timer then takes over when a successful
run is available on the tip of `main`.

[GitHub CLI artifact download](https://cli.github.com/manual/gh_run_download)
