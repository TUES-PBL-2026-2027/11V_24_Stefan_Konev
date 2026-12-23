FROM nginxinc/nginx-unprivileged:1.27-alpine

USER root
RUN rm -rf /usr/share/nginx/html/*
COPY --chown=101:101 nginx.conf /etc/nginx/conf.d/default.conf
COPY --chown=101:101 *.html /usr/share/nginx/html/
COPY --chown=101:101 css/ /usr/share/nginx/html/css/
COPY --chown=101:101 js/ /usr/share/nginx/html/js/
USER 101

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1:8080/health | grep -q "ok" || exit 1
