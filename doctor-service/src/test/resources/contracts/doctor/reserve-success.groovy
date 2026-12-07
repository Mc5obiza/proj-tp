import org.springframework.cloud.contract.spec.Contract

Contract.make {
	name 'reserve available slot'
	request {
		method PUT()
		url('/slots/10/reserve')
	}
	response {
		status OK()
		headers {
			contentType(applicationJson())
		}
		body([id: 10, doctorId: 7, startTime: '2030-01-02T09:00:00', endTime: '2030-01-02T09:30:00',
			  status: 'RESERVED'])
	}
}