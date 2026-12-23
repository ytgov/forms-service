/**
 * Makes alert text about restoring saved drafts visible after the user saves the form.
 */
document.addEventListener('DOMContentLoaded', function() {
        window.guideBridge.on("saveCompleted", function(event, payload) {
		document.querySelectorAll(".restoreDraftAlert").forEach(function (e) {
			e.classList.remove("not-visible");
		});
	});
});

