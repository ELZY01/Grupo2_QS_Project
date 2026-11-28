/**
 * UCs de um semestre do plano de estudos, agrupadas por ano curricular (1.º, 2.º, 3.º).
 * Cada UC só existe num semestre, por isso as do outro semestre não aparecem.
 */
export function unitsOfSemester(courseUnits, semester) {
  const byYear = new Map();
  courseUnits
    .filter((uc) => uc.semester == null || Number(uc.semester) === Number(semester))
    .sort((a, b) => (a.academicYear ?? 0) - (b.academicYear ?? 0) || a.name.localeCompare(b.name, 'pt'))
    .forEach((uc) => {
      const year = uc.academicYear ?? 0;
      if (!byYear.has(year)) byYear.set(year, []);
      byYear.get(year).push(uc);
    });
  return [...byYear.entries()].map(([year, units]) => ({ year, units }));
}

