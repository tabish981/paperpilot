#!/usr/bin/env bash
set -e
# Install required packages in Termux
pkg install -y nodejs git termux-api
# Ensure yarn is installed
yarn install || npm install -g yarn
# Navigate to project root (assumes this script is in server/scripts)
cd "$(dirname "$0")/../.."
# Install backend dependencies
cd server
npm ci
echo "Backend installed. To start the server, run ./scripts/start-server.sh"