# MongoDB chạy file này 1 lần, lúc volume còn trống (docker-entrypoint-initdb.d).
# Có bản dump (mongodump --db pbl4 --archive --gzip > db/mongo/pbl4.archive.gz) thì nạp vào.
if [ -f /docker-entrypoint-initdb.d/pbl4.archive.gz ]; then
	mongorestore --host 127.0.0.1 --username "$MONGO_INITDB_ROOT_USERNAME" --password "$MONGO_INITDB_ROOT_PASSWORD" \
		--authenticationDatabase admin --gzip --archive=/docker-entrypoint-initdb.d/pbl4.archive.gz
fi
