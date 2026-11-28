import { request } from './http';

const ENROLLMENT_ERRORS = {
  400: 'Os dados da inscrição são inválidos.',
  404: 'Estudante ou unidade curricular não encontrados.',
};

/**
 * GET /api/course-units
 * @returns {Promise<Array>} unidades curriculares disponíveis
 */
export function getCourseUnits() {
  return request('/course-units');
}

/**
 * GET /api/students/{studentId}/enrollments
 * @returns {Promise<Array>} inscrições (tentativas) do estudante
 */
export function getEnrollments(studentId) {
  return request(`/students/${studentId}/enrollments`, {}, ENROLLMENT_ERRORS);
}

/**
 * POST /api/students/{studentId}/enrollments
 * @param {number} studentId identificador do estudante
 * @param {object} enrollment { courseUnitId, schoolYear, semester, grade, status }
 */
export function createEnrollment(studentId, enrollment) {
  return request(
    `/students/${studentId}/enrollments`,
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(enrollment),
    },
    ENROLLMENT_ERRORS
  );
}

/**
 * DELETE /api/students/{id}/enrollments/{enrollmentId}
 * Apaga uma inscrição do histórico (só o administrador). Devolve null (204).
 */
export function deleteEnrollment(studentId, enrollmentId) {
  return request(
    `/students/${studentId}/enrollments/${enrollmentId}`,
    { method: 'DELETE' },
    { ...ENROLLMENT_ERRORS, 403: 'Só o administrador pode apagar inscrições.', 404: 'Esta inscrição já não existe.' }
  );
}
