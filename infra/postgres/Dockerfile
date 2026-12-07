FROM postgres:16
COPY infra/postgres/init-databases.sh /docker-entrypoint-initdb.d/01-init-databases.sh
RUN sed -i 's/\r$//' /docker-entrypoint-initdb.d/01-init-databases.sh && chmod 755 /docker-entrypoint-initdb.d/01-init-databases.sh
