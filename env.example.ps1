# Copy to .env.local.ps1 for local use. Supply secrets outside version control.
$env:INDOORNAV_BIND_ADDRESS = '127.0.0.1'
$env:INDOORNAV_DB_USERNAME = 'indoornav'
# $env:INDOORNAV_DB_PASSWORD = '<private MySQL password>'
# $env:INDOORNAV_ADMIN_PASSWORD = '<private admin password>'
# $env:INDOORNAV_SURVEYOR_PASSWORD = '<private surveyor password>'
# $env:INDOORNAV_ML_TOKEN = '<shared secret for Spring Boot and FastAPI>'
# $env:INDOORNAV_PYTHON = '<path to your virtual environment python.exe>'
# $env:INDOORNAV_MODEL_DIR = '<absolute path dedicated to this database>'
