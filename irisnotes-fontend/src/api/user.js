import request from './request'

export function getUserInfo(userId) {
  return request.get(`/user/${userId}`)
}

export function updateProfile(payload) {
  return request.put('/user/profile', payload)
}

export function login(account, password) {
  return request.post('/user/login', { account, password })
}

export function sendRegisterCode(email) {
  return request.post('/user/register/code', { email })
}

export function register(payload) {
  return request.post('/user/register', payload)
}
