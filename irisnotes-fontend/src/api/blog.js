import request from './request'

export function getRecentBlogs() {
  return request.get('/blog/recent')
}

export function getBlogDetail(id) {
  return request.get(`/blog/${id}`)
}

export function getAuthorBlogs(authorId, page = 1, size = 10) {
  return request.get(`/blog/author/${authorId}`, {
    params: { page, size }
  })
}

export function createBlog() {
  return request.post('/blog', {})
}

export function updateBlog(payload) {
  return request.put('/blog', payload)
}

export function publishBlog(id) {
  return request.patch(`/blog/${id}/publish`)
}

export function changeBlogVisibility(id, isPublic) {
  return request.patch(`/blog/${id}/visibility`, { isPublic })
}

export function deleteBlog(id) {
  return request.delete(`/blog/${id}`)
}
