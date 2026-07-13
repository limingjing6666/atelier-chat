const http = require('http');

const req = http.request({
  hostname: '127.0.0.1',
  port: 8080,
  path: '/api/stream?message=test',
  method: 'GET'
}, (res) => {
  res.on('data', (chunk) => {
    console.log('CHUNK:', JSON.stringify(chunk.toString()));
  });
});
req.on('error', console.error);
req.end();
