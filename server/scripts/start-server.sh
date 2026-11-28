#!/usr/bin/env bash
set -e
# Navigate to backend directory (assumes this script is in server/scripts)
cd "$(dirname "$0")/../.."
cd server
# Start the Node.js server
# Adjust the command if your package.json defines a different start script
npm run start:server
