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

Run **Website → Run workflow** on `main` for the first deployment. The workflow
checks the active Git revision at `/deployment.txt` and checks that the page and
dictionary manifest load over HTTPS.
