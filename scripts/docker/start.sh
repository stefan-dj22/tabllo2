
#!/usr/bin/env bash

set -e

echo "===================================="
echo "  Building and starting application"
echo "===================================="

# Build and start Docker containers
docker compose up --build -d --wait

echo ""
echo "Docker application is running!"
echo "Opening http://localhost:8080/"

# Open browser (supports common Linux desktop environments)
if command -v xdg-open >/dev/null 2>&1; then
    xdg-open "http://localhost:8080/"
elif command -v sensible-browser >/dev/null 2>&1; then
    sensible-browser "http://localhost:8080/"
else
    echo "Please open http://localhost:8080/ in your browser."
fi

echo ""
echo "Done!"
