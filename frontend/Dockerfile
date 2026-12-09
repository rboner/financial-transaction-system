FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY proxy_api.inc /etc/nginx/conf.d/proxy_api.inc
COPY security_headers.inc /etc/nginx/conf.d/security_headers.inc
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
