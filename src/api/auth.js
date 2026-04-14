import http from './http'

export function login(data) {
  return http.post('/user/login', data)
}

export function register(data) {
  return http.post('/user/register', data)
}

export function logout() {
  return http.post('/user/logout')
}

export function fetchUserInfo() {
  return http.get('/user/info')
}

export function fetchUserRole() {
  return http.get('/user/role')
}
