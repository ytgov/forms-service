// Building UP activity types per category: [stored value (English), French label]
var _buildingUpActivityTypes = {
  'Employment assistance services for individuals': [
    ['Counselling and case management', 'Conseils et gestion de dossier'],
    ['Job search assistance', 'Aide à la recherche d’emploi'],
    ['Resource centre', 'Centre de ressources']
  ],
  'Skills development': [
    ['Foundational skills', 'Compétences de base'],
    ['Formative skills', 'Compétences transversales'],
    ['Occupational skills training', 'Formation professionnelle']
  ],
  'Work experience': [
    ['Wage subsidies', 'Subventions salariales'],
    ['Job creation partnerships', 'Partenariats pour la création d’emplois'],
    ['Self-employment assistance', 'Aide au travail autonome'],
    ['Work placements', 'Placement professionnel']
  ],
  'Employer support services': [
    ['Human resource development', 'Développement des ressources humaines'],
    ['Employee growth and succession planning', 'Croissance professionnelle et planification de la relève'],
    ['Recruitment and retention', 'Recrutement et maintien en poste']
  ],
  'Labour market information': [
    ['Research', 'Recherche']
  ]
};

/**
 * Activity type choices for an activity category (Building UP)
 * @name getActivityTypeOptions Get activity type options
 * @param {*} category Activity category
 */
function getActivityTypeOptions(category) {
  return (_buildingUpActivityTypes[category] || []).map(function (t) { return t[0] + '=' + t[0]; });
}

/**
 * Activity type choices for an activity category, with French labels (Building UP)
 * @name getActivityTypeOptionsFr Get activity type options (French)
 * @param {*} category Activity category
 */
function getActivityTypeOptionsFr(category) {
  return (_buildingUpActivityTypes[category] || []).map(function (t) { return t[0] + '=' + t[1]; });
}
