#!/usr/bin/env bash
# Prepares a fresh Ubuntu or Debian VPS for automatic deploys. Run once, as root:
#   curl -fsSL https://raw.githubusercontent.com/LuisTigre/miss-laura/main/deploy/setup-vps.sh -o setup-vps.sh
#   bash setup-vps.sh
# It is safe to run again. Running it again creates a new deploy key and cancels the old one.
set -euo pipefail

APP_DIR=/opt/misslaura
DEPLOY_USER=deploy

if [ "$(id -u)" -ne 0 ]; then
  echo "Run this script as root." >&2
  exit 1
fi
# shellcheck source=/dev/null
. /etc/os-release
case "${ID:-}" in
  ubuntu | debian) ;;
  *)
    echo "This script supports Ubuntu and Debian only (found: ${ID:-unknown})." >&2
    exit 1
    ;;
esac

export DEBIAN_FRONTEND=noninteractive

echo "== Packages"
apt-get update -q
apt-get install -y -q ca-certificates curl ufw fail2ban python3-systemd unattended-upgrades openssh-server

echo "== Docker"
if ! docker compose version >/dev/null 2>&1; then
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL "https://download.docker.com/linux/$ID/gpg" -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/$ID $VERSION_CODENAME stable" \
    >/etc/apt/sources.list.d/docker.list
  apt-get update -q
  apt-get install -y -q docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
systemctl enable --now docker

echo "== Security updates"
cat >/etc/apt/apt.conf.d/20auto-upgrades <<'CONF'
APT::Periodic::Update-Package-Lists "1";
APT::Periodic::Unattended-Upgrade "1";
CONF

echo "== Firewall (SSH, HTTP and HTTPS only)"
# Keep the SSH port that is in use, so this never locks you out.
ssh_ports="$(sshd -T 2>/dev/null | awk '$1 == "port" {print $2}' | sort -u)"
for port in ${ssh_ports:-22}; do
  ufw allow "$port/tcp"
done
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable

echo "== Brute force protection for SSH"
cat >/etc/fail2ban/jail.d/sshd.local <<'CONF'
[sshd]
enabled = true
backend = systemd
CONF
systemctl enable fail2ban
systemctl restart fail2ban

echo "== Deploy user"
if ! id "$DEPLOY_USER" >/dev/null 2>&1; then
  useradd --create-home --shell /bin/bash "$DEPLOY_USER"
fi
# The docker group is as powerful as root on this server: protect the deploy key accordingly.
usermod -aG docker "$DEPLOY_USER"
install -d -o "$DEPLOY_USER" -g "$DEPLOY_USER" -m 0750 "$APP_DIR" "$APP_DIR/releases"

home="$(getent passwd "$DEPLOY_USER" | cut -d: -f6)"
install -d -o "$DEPLOY_USER" -g "$DEPLOY_USER" -m 0700 "$home/.ssh"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
ssh-keygen -q -t ed25519 -N "" -C "github-actions-miss-laura" -f "$tmp/key"
install -o "$DEPLOY_USER" -g "$DEPLOY_USER" -m 0600 "$tmp/key.pub" "$home/.ssh/authorized_keys"

ip="$(curl -4 -fsS --max-time 10 https://api.ipify.org || hostname -I | awk '{print $1}')"
read -r key_type key_value _ </etc/ssh/ssh_host_ed25519_key.pub

cat <<OUT

============================================================
The server is ready. In GitHub open the repository, then
Settings > Secrets and variables > Actions, and add:

Secret VPS_HOST:
$ip

Secret VPS_KNOWN_HOSTS:
$ip $key_type $key_value

Secret VPS_SSH_KEY (all lines, BEGIN and END included):
$(cat "$tmp/key")

Variable APP_DOMAIN (temporary address, until you have a domain):
misslaura.${ip//./-}.sslip.io

The private key is not kept on this server. Do not share it or
paste it in a chat. Clear this screen when you are done.
The other values are listed in docs/DEPLOY.md.
============================================================
OUT
