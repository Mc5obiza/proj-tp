import org.springframework.cloud.contract.spec.Contract

Contract.make {
	name 'get available slot'
	request {
		method GET()
		url('/slots/10')
	}
	response {
		status OK()
		headers {
			contentType(applicationJson())
		}
		body([id: 10, doctorId: 7, startTime: '2030-01-02T09:00:00', endTime: '2030-01-02T09:30:00',
			  status: 'AVAILABLE'])
	}
}
