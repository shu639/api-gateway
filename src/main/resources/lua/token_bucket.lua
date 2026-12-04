-- Token bucket rate limiter executed atomically in Redis.
-- KEYS[1] bucket key
-- ARGV[1] refill qps, ARGV[2] burst capacity, ARGV[3] cost
local key = KEYS[1]
local qps = tonumber(ARGV[1])
local burst = tonumber(ARGV[2])
local cost = tonumber(ARGV[3])

if qps <= 0 then
    return {1, math.floor(burst), 0}
end
if burst < 1 then
    burst = 1
end

local now_parts = redis.call('TIME')
local now = tonumber(now_parts[1]) * 1000 + math.floor(tonumber(now_parts[2]) / 1000)

local data = redis.call('HMGET', key, 'tokens', 'ts')
local tokens = tonumber(data[1])
local ts = tonumber(data[2])
if tokens == nil then
    tokens = burst
end
if ts == nil then
    ts = now
end

local elapsed = now - ts
if elapsed < 0 then
    elapsed = 0
end
tokens = math.min(burst, tokens + elapsed * qps / 1000)

local allowed = 0
if tokens >= cost then
    allowed = 1
    tokens = tokens - cost
end

redis.call('HSET', key, 'tokens', tostring(tokens), 'ts', tostring(now))
local ttl = math.floor(burst / qps * 1000) + 1000
if ttl < 1000 then
    ttl = 1000
end
redis.call('PEXPIRE', key, ttl)

local retry_after = 0
if allowed == 0 then
    retry_after = math.ceil((cost - tokens) * 1000 / qps)
end

return {allowed, math.floor(tokens), retry_after}
