FROM golang:1.26-alpine AS build
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN CGO_ENABLED=0 go build -o /api ./cmd/api

FROM alpine:3.22
# tzdata: giờ trả về và thống kê theo ngày dùng múi giờ máy (TZ trong docker-compose.yml)
RUN apk add --no-cache tzdata
COPY --from=build /api /usr/local/bin/api
USER nobody
EXPOSE 8080
CMD ["api"]
