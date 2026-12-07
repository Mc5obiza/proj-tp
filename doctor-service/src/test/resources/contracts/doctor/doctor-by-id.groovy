import org.springframework.cloud.contract.spec.Contract

Contract.make {
	name 'get doctor contact by id'
	request {
		method GET()
		url('/doctors/7')
	}
	response {
		status OK()
		headers {
			contentType(applicationJson())
		}
		body([
			id: 7,
			userId: 42,
			firstName: 'Amira',
			lastName: 'Ben Salem',
			specialty: 'Cardiology',
			email: 'doctor@example.test',
			phone: '+21620000001',
			active: true
		])
	}
}
