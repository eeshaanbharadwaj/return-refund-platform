# ---- Stage 1: Build ----
FROM node:20-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --prefer-offline --no-audit
COPY . .
RUN ./node_modules/.bin/vite build

# ---- Stage 2: Serve with Nginx ----
FROM nginxinc/nginx-unprivileged:1.27-alpine
# Remove default nginx config
RUN rm -f /etc/nginx/conf.d/default.conf
# Copy custom nginx config
COPY --chown=nginx:nginx nginx.conf /etc/nginx/conf.d/default.conf
# Copy built assets from build stage
COPY --chown=nginx:nginx --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=5s --start-period=20s --retries=10 \
  CMD curl -f http://localhost:80/ || exit 1
CMD ["nginx", "-g", "daemon off;"]
