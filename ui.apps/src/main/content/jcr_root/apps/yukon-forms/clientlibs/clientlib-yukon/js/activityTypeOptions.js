/**
 * Activity type choices for an activity category (Building UP)
 * @name getActivityTypeOptions Get activity type options
 * @param {*} category Activity category
 */
function getActivityTypeOptions(category) {
  var byCategory = {
    'Employment assistance services for individuals': ['Counselling and case management', 'Job search assistance', 'Resource centre'],
    'Skills development': ['Foundational skills', 'Formative skills', 'Occupational skills training'],
    'Work experience': ['Wage subsidies', 'Job creation partnerships', 'Self-employment assistance', 'Work placements'],
    'Employer support services': ['Human resource development', 'Employee growth and succession planning', 'Recruitment and retention'],
    'Labour market information': ['Research']
  };
  return (byCategory[category] || []).map(function (t) { return t + '=' + t; });
}
